import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;


public class Utils {
    public static String timeLeftHuman(LocalDateTime due){
        if(due==null) return "No due date";
        Duration d = Duration.between(LocalDateTime.now(), due);
        if(d.isNegative()) return "Overdue";
        long days = d.toDays();
        long hours = d.toHours()%24;
        long mins = d.toMinutes()%60;
        if(days>0) return days+"d " + hours+"h";
        if(hours>0) return hours+"h " + mins+"m";
        return mins+"m";
    }
}