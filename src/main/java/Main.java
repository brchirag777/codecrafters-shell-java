$ cat << 'JAVAEOF'
import java.io.File;
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        
        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();
            
            if (input.startsWith("type ")) {
                String cmd = input.substring(5);
                if (cmd.equals("echo") || cmd.equals("exit") || cmd.equals("type")) {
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
                System.out.println(input + ": command not found");
            }
        }
    }
    
    private static String findInPath(String cmd) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        
        String[] dirs = pathEnv.split(":");
        for (String dir : dirs) {
            File file = new File(dir, cmd);
            if (file.isFile() && file.canExecute()) {
                return file.getPath();
            }
        }
        return null;
    }
}
JAVAEOF

import java.io.File;
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);
        
        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();
            
            if (input.startsWith("type ")) {
                String cmd = input.substring(5);
                if (cmd.equals("echo") || cmd.equals("exit") || cmd.equals("type")) {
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
                System.out.println(input + ": command not found");
            }
        }
    }
    
    private static String findInPath(String cmd) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        
        String[] dirs = pathEnv.split(":");
        for (String dir : dirs) {
            File file = new File(dir, cmd);
            if (file.isFile() && file.canExecute()) {
                return file.getPath();
            }
        }
        return null;
    }
}
