import java.io.File;
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        
        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();
            
            if (input.equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
            } else if (input.startsWith("type ")) {
                String cmd = input.substring(5);
                if (cmd.equals("echo") || cmd.equals("exit") || cmd.equals("type") || cmd.equals("pwd")) {
                    System.out.println(cmd + " is a shell builtin");
                } else {
                    String found = findInPath(cmd);
                    if (found != null) {
                        System.out.println(cmd + " is " + found);
                    } else {
                        System.out.println(cmd + ": not found");
                    }
                }
            } else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            } else if (input.equals("exit 0") || input.equals("exit")) {
                break;
            } else {
                String[] parts = input.split("\\s+");
                String cmd = parts[0];
                String found = findInPath(cmd);
                if (found != null) {
                    new ProcessBuilder(parts).inheritIO().start().waitFor();
                } else {
                    System.out.println(input + ": command not found");
                }
            }
        }
    }
    
    private static String findInPath(String cmd) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        
        String[] dirs = pathEnv.split(File.pathSeparator);
        for (String dir : dirs) {
            File file = new File(dir, cmd);
            if (file.isFile() && file.canExecute()) {
                return file.getPath();
            }
        }
        return null;
    }
}