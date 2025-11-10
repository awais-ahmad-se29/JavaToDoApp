import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class Task {
    private String id;
    private String title; // first line title
    private String due;   // ISO datetime string or empty
    private String body;  // multiline tasks/notes
    private long lastEdited; // epoch millis

    public Task(String title, String due, String body) {
        this.id = UUID.randomUUID().toString();
        this.title = title == null ? "" : title;
        this.due = due == null ? "" : due;
        this.body = body == null ? "" : body;
        this.lastEdited = System.currentTimeMillis();
    }

    // For loading from storage with existing id & timestamp
    public Task(String id, String title, String due, String body, long lastEdited) {
        this.id = id;
        this.title = title;
        this.due = due;
        this.body = body;
        this.lastEdited = lastEdited;
    }

    public String getId(){return id;}
    public String getTitle(){return title;}
    public String getDue(){return due;}
    public String getBody(){return body;}
    public long getLastEdited(){return lastEdited;}

    public void setTitle(String t){ this.title = t; touch(); }
    public void setDue(String d){ this.due = d; touch(); }
    public void setBody(String b){ this.body = b; touch(); }
    private void touch(){ this.lastEdited = System.currentTimeMillis(); }

    public boolean hasDue() {
        return due != null && !due.isBlank();
    }
    public LocalDateTime getDueAsDateTime() {
        if (!hasDue()) return null;
        try {
            // Try parsing ISO date-time format
            return LocalDateTime.parse(due, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (Exception e) {
            // Try parsing date-only string
            try {
                LocalDate date = LocalDate.parse(due, DateTimeFormatter.ISO_LOCAL_DATE);
                return date.atStartOfDay();
            } catch (Exception ex) {
                return null; // gracefully fail instead of crashing
            }
        }
    }

    // Serialization as .txt block (human readable, preserves formatting)
    public String serialize(){
        StringBuilder sb = new StringBuilder();
        sb.append("ID:").append(id).append('\n');
        sb.append("TITLE:").append(title.replace("\n","\\n")).append('\n');
        sb.append("DUE:").append(due).append('\n');
        sb.append("LASTEDIT:").append(lastEdited).append('\n');
        sb.append("BODY:\n");
        sb.append(body).append('\n');
        sb.append("===TASK-END===\n");
        return sb.toString();
    }

    public static Task deserializeBlock(String block){
        // parse simple blocks created by serialize()
        String[] lines = block.split("\n");
        String id=""; String title=""; String due=""; long last=System.currentTimeMillis();
        StringBuilder body = new StringBuilder();
        int i=0;
        for(; i<lines.length; i++){
            String L = lines[i];
            if(L.startsWith("ID:")) { id = L.substring(3); }
            else if(L.startsWith("TITLE:")) { title = L.substring(6).replace("\\n","\n"); }
            else if(L.startsWith("DUE:")) { due = L.substring(4); }
            else if(L.startsWith("LASTEDIT:")) { try { last = Long.parseLong(L.substring(9)); } catch(Exception e){} }
            else if(L.equals("BODY:")) { i++; break; }
        }
        for(; i<lines.length; i++){
            String L = lines[i];
            if(L.equals("===TASK-END===")) break;
            body.append(L).append('\n');
        }
        return new Task(id, title, due, body.toString().trim(), last);
    }
}