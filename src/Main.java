import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.text.*;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Main extends Application {
    private Stage primary;
    private ObservableList<Task> tasks = FXCollections.observableArrayList();
    private VBox listsContainer;
    private ComboBox<String> filterBox;
    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Override
    public void start(Stage stage) {
        this.primary = stage;
        Storage.ensureDataDir();
        tasks.addAll(Storage.loadAll());

        // Initial Scene (not shown, but still CSS applied)
        StackPane root = new StackPane();
        TextArea textArea = new TextArea();
        root.getChildren().add(textArea);
        Scene scene = new Scene(root, 600, 400);
        scene.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        stage.setScene(scene);

        // Splash Scene
        Scene splash = makeSplashScene();
        splash.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        primary.setScene(splash);
        primary.setTitle("Todo App");
        primary.setWidth(900); primary.setHeight(600);
        primary.show();

        // show splash for 4 seconds then show main
        PauseTransition pt = new PauseTransition(Duration.seconds(4));
        pt.setOnFinished(e -> {
            Scene main = makeMainScene();
            main.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
            primary.setScene(main);
        });
        pt.play();

        startDueChecker();
    }

    private Scene makeSplashScene(){
        StackPane root = new StackPane();
        root.setStyle("-fx-background-color: linear-gradient(#FFF9C4, #FFECB3);");
        VBox box = new VBox(10);
        box.setAlignment(Pos.CENTER);
        Text title = new Text("Todo App");
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 48));
        Text subtitle = new Text("Simple, warm & calm TODOs");
        subtitle.setFont(Font.font(18));
        box.getChildren().addAll(title, subtitle);
        root.getChildren().add(box);
        Scene sc = new Scene(root);
        sc.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        return sc;
    }

    private Scene makeMainScene(){
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root"); // apply CSS root style

        // top bar with filter label and dropdown
        HBox topbar = new HBox(8);
        topbar.setPadding(new Insets(12));
        topbar.setAlignment(Pos.CENTER_RIGHT);

        Label filterLabel = new Label("Filter:");
        filterLabel.setFont(Font.font("Segoe UI", FontWeight.SEMI_BOLD, 14));
        filterLabel.setTextFill(Color.web("#4d3b00"));

        filterBox = new ComboBox<>(FXCollections.observableArrayList("last edited","least time remaining","most time remaining","no due date"));
        filterBox.setValue("least time remaining");
        filterBox.setOnAction(e -> refreshListViews());

        topbar.getChildren().addAll(filterLabel, filterBox);
        root.setTop(topbar);

        // center lists
        ScrollPane sp = new ScrollPane();
        sp.setFitToWidth(true);
        listsContainer = new VBox(12);
        listsContainer.setPadding(new Insets(18));
        sp.setContent(listsContainer);
        sp.setStyle("-fx-background-color: transparent;"); // allow CSS background to show
        root.setCenter(sp);

        // right-bottom floating '+' button
        StackPane bottomPane = new StackPane();
        bottomPane.setPadding(new Insets(12));

        // + button
        Button add = new Button("+");
        add.setFont(Font.font(24));
        add.setPrefSize(64, 64);

        add.setStyle(
                "-fx-background-color: #FFC107;" +
                        "-fx-background-radius: 25px;" +
                        "-fx-border-radius: 12px;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 8, 0, 0, 4);" +
                        "-fx-cursor: hand;"
        );

        add.setOnAction(e -> openEditor(null));
        StackPane.setAlignment(add, Pos.BOTTOM_RIGHT);
        bottomPane.getChildren().add(add);
        root.setBottom(bottomPane);

        // Power Button (red, left-bottom)
        Button power = new Button();
        power.setPrefSize(64, 64);
        power.setStyle(
                "-fx-background-color: #E53935;" +
                        "-fx-background-radius: 25px;" +
                        "-fx-border-radius: 12px;" +
                        "-fx-cursor: hand;" +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 8, 0, 0, 4);"
        );

// Create the "power" symbol using shapes
        Circle outer = new Circle(16, Color.TRANSPARENT);
        outer.setStroke(Color.WHITE);
        outer.setStrokeWidth(3);

        Line line = new Line(0, -12, 0, -4);
        line.setStroke(Color.WHITE);
        line.setStrokeWidth(3);

        StackPane symbol = new StackPane(outer, line);
        symbol.setPrefSize(64, 64);

        power.setGraphic(symbol);
        power.setOnAction(e -> Platform.exit());
        StackPane.setAlignment(power, Pos.BOTTOM_LEFT);
        bottomPane.getChildren().add(power);


        refreshListViews();

        Scene main = new Scene(root, 900, 600);
        main.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        return main;
    }

    private void refreshListViews(){
        listsContainer.getChildren().clear();
        if (tasks.isEmpty()) {
            Label nothing = new Label("Nothing to show here.\nClick the '+' button to create a list");
            nothing.setFont(Font.font(18));
            nothing.setTextAlignment(TextAlignment.CENTER);
            VBox.setMargin(nothing, new Insets(50));
            nothing.setAlignment(Pos.CENTER);
            listsContainer.setAlignment(Pos.CENTER);
            listsContainer.getChildren().add(nothing);
            return;
        }

        List<Task> ordered = new ArrayList<>(tasks);
        String f = filterBox.getValue();
        Comparator<Task> comp = (a,b)->0;
        if("last edited".equals(f)) comp = Comparator.comparingLong(Task::getLastEdited).reversed();
        else if("least time remaining".equals(f)) comp = Comparator.comparing(t -> {
            LocalDateTime d = t.getDueAsDateTime();
            return d==null ? LocalDateTime.MAX : d;
        });
        else if("most time remaining".equals(f)) comp = Comparator.<Task, LocalDateTime>comparing(t -> {
            LocalDateTime d = t.getDueAsDateTime();
            return d==null ? LocalDateTime.MIN : d;
        }).reversed();
        else if("no due date".equals(f)) {
            comp = Comparator
                    .comparing(Task::hasDue) // false (no due) first, true (has due) later
                    .thenComparing(Comparator.comparingLong(Task::getLastEdited).reversed());
        }

        ordered.sort(comp);

        for(Task t: ordered){
            listsContainer.getChildren().add(createListCard(t));
        }
    }

    private Node createListCard(Task t){
        HBox card = new HBox();
        card.setPadding(new Insets(12));
        card.setSpacing(10);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setStyle("-fx-background-color: #FFECB3; -fx-background-radius: 12px; -fx-border-radius:12px; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08),6,0,0,2);");

        VBox left = new VBox(6);
        Text title = new Text(t.getTitle().isBlank()?"(untitled)":t.getTitle());
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 18));
        Text meta = new Text(t.hasDue()? Utils.timeLeftHuman(t.getDueAsDateTime()) : "No due date");
        meta.setFont(Font.font(12));
        left.getChildren().addAll(title, meta);
        HBox.setHgrow(left, Priority.ALWAYS);

        HBox buttons = new HBox(6);
        Button open = new Button("Open");
        Button edit = new Button("Edit");
        Button del = new Button("Delete");
        open.setOnAction(e-> openViewer(t));
        edit.setOnAction(e-> openEditor(t));
        del.setOnAction(e-> confirmDelete(t));
        buttons.getChildren().addAll(open, edit, del);

        card.getChildren().addAll(left, buttons);
        return card;
    }

    private void openViewer(Task t){
        Stage s = new Stage();
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        Text title = new Text(t.getTitle());
        title.setFont(Font.font("Segoe UI", FontWeight.BOLD, 24));
        TextArea ta = new TextArea(t.getBody());
        ta.setEditable(false);
        ta.setWrapText(true);

        // ✅ Apply CSS to TextArea automatically
        ta.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());

        VBox top = new VBox(6, title, new Text(t.hasDue()?"Due: "+t.getDue():""));
        root.setTop(top);
        root.setCenter(ta);
        Scene sc = new Scene(root,600,400);
        sc.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        s.setScene(sc);
        s.setTitle("View - "+t.getTitle());
        s.show();
    }

    private void openEditor(Task t){
        Stage s = new Stage();
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        TextField titleField = new TextField();
        titleField.setPromptText("Title");
        titleField.setFont(Font.font(16));
        titleField.getStyleClass().add("title");
        TextField dueField = new TextField();
        dueField.setPromptText("Due (yyyy-MM-dd'T'HH:mm:ss) - optional");
        dueField.getStyleClass().add("due");
        TextArea body = new TextArea();
        body.setPromptText("Write tasks here. Each line can be a sub-task.");

        // ✅ Apply CSS to editor TextArea
        body.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());

        if(t!=null){
            titleField.setText(t.getTitle());
            dueField.setText(t.getDue());
            body.setText(t.getBody());
        }

        Button save = new Button("Save");
        save.setOnAction(e->{
            String ttl = titleField.getText();
            String due = dueField.getText();
            String b = body.getText();
            if(t==null){
                Task newt = new Task(ttl, due, b);
                tasks.add(newt);
                Storage.saveTask(newt);
            } else {
                t.setTitle(ttl);
                t.setDue(due);
                t.setBody(b);
                Storage.saveTask(t);
                tasks.removeIf(x->x.getId().equals(t.getId()));
                tasks.add(t);
            }
            refreshListViews();
            s.close();
        });

        VBox v = new VBox(8, titleField, dueField, body, save);
        root.setCenter(v);
        Scene sc = new Scene(root,700,500);
        sc.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        s.setScene(sc);
        s.setTitle(t==null?"Create List":"Edit List");
        s.show();
    }

    private void confirmDelete(Task t){
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Delete '"+t.getTitle()+"'?", ButtonType.YES, ButtonType.CANCEL);
        a.setHeaderText("Confirm deletion");
        a.showAndWait().ifPresent(bt->{
            if(bt==ButtonType.YES){
                tasks.removeIf(x->x.getId().equals(t.getId()));
                Storage.deleteTaskFile(t);
                refreshListViews();
            }
        });
    }

    private void startDueChecker(){
        TimelineChecker checker = new TimelineChecker();
        checker.start();
    }

    private class TimelineChecker {
        private Timer timer = new Timer(true);
        private Set<String> prompted = new HashSet<>();
        public void start(){
            timer.scheduleAtFixedRate(new TimerTask(){
                @Override public void run(){
                    Platform.runLater(() -> checkDue());
                }
            }, 0, 5000);
        }

        private void checkDue(){
            LocalDateTime now = LocalDateTime.now();
            for(Task t: tasks){
                if(t.hasDue()){
                    LocalDateTime due = t.getDueAsDateTime();
                    if(due!=null && !due.isAfter(now) && !prompted.contains(t.getId())){
                        prompted.add(t.getId());
                        showDonePrompt(t);
                    }
                }
            }
        }
    }

    private void showDonePrompt(Task t){
        Stage s = new Stage();
        HBox root = new HBox(10);
        root.setPadding(new Insets(8));
        root.setStyle("-fx-background-color: #FFF8E1; -fx-background-radius:10px; -fx-border-radius:10px; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1),6,0,0,2);");
        Text tx = new Text("Task '"+t.getTitle()+"' is due. Mark as done?");
        Button yes = new Button("Yes");
        Button no = new Button("No");
        root.getChildren().addAll(tx, yes, no);
        Scene sc = new Scene(root);
        s.setScene(sc);
        s.initOwner(primary);
        s.setWidth(420); s.setHeight(80);
        s.setX(primary.getX()+20); s.setY(primary.getY()+primary.getHeight()-120);
        s.show();

        PauseTransition timeout = new PauseTransition(Duration.seconds(15));
        timeout.setOnFinished(e->{ if(s.isShowing()) s.close(); });
        timeout.play();

        yes.setOnAction(e->{
            Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Delete list '"+t.getTitle()+"' permanently?", ButtonType.YES, ButtonType.CANCEL);
            a.showAndWait().ifPresent(bt->{ if(bt==ButtonType.YES){ tasks.removeIf(x->x.getId().equals(t.getId())); Storage.deleteTaskFile(t); refreshListViews(); } });
            s.close();
        });
        no.setOnAction(e->{ s.close(); });
    }

    public static void main(String[] args){ launch(args); }
}
