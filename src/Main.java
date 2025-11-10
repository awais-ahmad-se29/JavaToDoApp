import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.*;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.*;
import javafx.stage.Stage;
import javafx.util.Duration;


import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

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

        StackPane root = new StackPane();
        TextArea textArea = new TextArea();
        root.getChildren().add(textArea);
        Scene scene = new Scene(root, 600, 400);
        scene.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        stage.setScene(scene);


        Scene splash = makeSplashScene();
        primary.setScene(splash);
        splash.getStylesheets().add(getClass().getResource("/resources/style.css").toExternalForm());
        primary.setTitle("Todo App");
        primary.setWidth(900); primary.setHeight(600);
        primary.show();

        // show splash for 4 seconds then show main
        PauseTransition pt = new PauseTransition(Duration.seconds(4));
        pt.setOnFinished(e -> primary.setScene(makeMainScene()));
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
        return new Scene(root);
    }

    private Scene makeMainScene(){
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #FFF9C4;");

        // top bar with filters
        HBox topbar = new HBox();
        topbar.setPadding(new Insets(12));
        topbar.setAlignment(Pos.CENTER_RIGHT);
        filterBox = new ComboBox<>(FXCollections.observableArrayList("last edited","least time remaining","most time remaining","no due date"));
        filterBox.setValue("least time remaining");
        filterBox.setOnAction(e -> refreshListViews());
        topbar.getChildren().add(filterBox);
        root.setTop(topbar);

        // center lists
        ScrollPane sp = new ScrollPane();
        sp.setFitToWidth(true);
        listsContainer = new VBox(12);
        listsContainer.setPadding(new Insets(18));
        sp.setContent(listsContainer);
        root.setCenter(sp);

        // right-bottom floating '+' button
        StackPane bottomPane = new StackPane();
        bottomPane.setPadding(new Insets(12));

        Button add = new Button("+");
        add.setFont(Font.font(24));
        add.setPrefSize(64, 64);

// Rounded-square button style
        add.setStyle(
                "-fx-background-color: #FFC107;" +
                        "-fx-background-radius: 25px;" +       // <--- Controls smoothness (corner roundness)
                        "-fx-border-radius: 12px;" +           // <--- Keep this same as background-radius
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.25), 8, 0, 0, 4);" +
                        "-fx-cursor: hand;"
        );

        add.setOnAction(e -> openEditor(null));
        StackPane.setAlignment(add, Pos.BOTTOM_RIGHT);
        bottomPane.getChildren().add(add);
        root.setBottom(bottomPane);


        refreshListViews();

        return new Scene(root);
    }

    private void refreshListViews(){
        listsContainer.getChildren().clear();
        if (tasks.isEmpty()) {
            Label nothing = new Label("Nothing to show here.\nClick the '+' button to create a list");
            nothing.setFont(Font.font(18));
            nothing.setTextAlignment(TextAlignment.CENTER);
            VBox.setMargin(nothing, new Insets(50));
            nothing.setAlignment(Pos.CENTER); // centers text within the label
            listsContainer.setAlignment(Pos.CENTER); // centers the label within VBox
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
        else if("no due date".equals(f)) comp = Comparator.<Task, Boolean>comparing(t-> t.hasDue()).thenComparingLong(Task::getLastEdited).reversed();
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
        VBox top = new VBox(6, title, new Text(t.hasDue()?"Due: "+t.getDue():""));
        root.setTop(top);
        root.setCenter(ta);
        s.setScene(new Scene(root,600,400));
        s.setTitle("View - "+t.getTitle());
        s.show();
    }

    private void openEditor(Task t){
        Stage s = new Stage();
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(12));
        TextField titleField = new TextField();
        titleField.setPromptText("Title (first line)");
        titleField.setFont(Font.font(16));
        TextField dueField = new TextField();
        dueField.setPromptText("Due (yyyy-MM-dd'T'HH:mm:ss) - optional");
        TextArea body = new TextArea();
        body.setPromptText("Write tasks here. Each line can be a sub-task.");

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
                // update tasks list to trigger UI
                tasks.removeIf(x->x.getId().equals(t.getId()));
                tasks.add(t);
            }
            refreshListViews();
            s.close();
        });

        VBox v = new VBox(8, titleField, dueField, body, save);
        root.setCenter(v);
        Scene sc = new Scene(root,700,500);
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

    // due checker shows 15s prompt on left-bottom asking if task was done when the due time passes
    private void startDueChecker(){
        TimelineChecker checker = new TimelineChecker();
        checker.start();
    }

    // internal due-checker using a separate Timer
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
