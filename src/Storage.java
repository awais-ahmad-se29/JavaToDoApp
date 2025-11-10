import java.io.*;
        import java.nio.file.*;
        import java.util.*;

public class Storage {
    private static final Path DATA_DIR = Paths.get("data");

    public static void ensureDataDir(){
        try{ if(!Files.exists(DATA_DIR)) Files.createDirectories(DATA_DIR); } catch(IOException e){ e.printStackTrace(); }
    }

    public static void saveTask(Task t){
        ensureDataDir();
        Path file = DATA_DIR.resolve(t.getId()+".txt");
        try(BufferedWriter bw = Files.newBufferedWriter(file)){
            bw.write(t.serialize());
        } catch(IOException e){ e.printStackTrace(); }
    }

    public static void deleteTaskFile(Task t){
        Path file = DATA_DIR.resolve(t.getId()+".txt");
        try{ Files.deleteIfExists(file); } catch(IOException e){ e.printStackTrace(); }
    }

    public static List<Task> loadAll(){
        ensureDataDir();
        List<Task> result = new ArrayList<>();
        try(DirectoryStream<Path> ds = Files.newDirectoryStream(DATA_DIR, "*.txt")){
            for(Path p: ds){
                String content = Files.readString(p);
                // there might be multiple task blocks; parse by ===TASK-END=== marker
                String[] blocks = content.split("===TASK-END===\\n");
                for(String b: blocks){
                    if(b.trim().isEmpty()) continue;
                    Task t = Task.deserializeBlock(b+"===TASK-END===\n");
                    result.add(t);
                }
            }
        } catch(IOException e){ e.printStackTrace(); }
        return result;
    }
}