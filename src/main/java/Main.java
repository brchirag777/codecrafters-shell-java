import java.io.File;
import java.util.*;

public class Main {
    private static String currentDir = System.getProperty("user.dir");

    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();

            List<String> parts = parseArgs(input);
            if (parts.isEmpty()) continue;

            String cmd = parts.get(0);

            if (cmd.equals("pwd")) {
                System.out.println(currentDir);
            } else if (cmd.equals("cd")) {
                if (parts.size() < 2) continue;
                String path = parts.get(1);
                if (path.equals("~")) {
                    path = System.getenv("HOME");
                }
                File dir = new File(path);
                if (!dir.isAbsolute()) {
                    dir = new File(currentDir, path);
                }
                if (dir.isDirectory()) {
                    currentDir = dir.getCanonicalPath();
                } else {
                    System.out.println("cd: " + parts.get(1) + ": No such file or directory");
                }
            } else if (cmd.equals("type")) {
                if (parts.size() < 2) continue;
                String target = parts.get(1);
                if (target.equals("echo") || target.equals("exit") || target.equals("type") || target.equals("pwd") || target.equals("cd")) {
                    System.out.println(target + " is a shell builtin");
                } else {
                    String found = findInPath(target);
                    if (found != null) {
                        System.out.println(target + " is " + found);
                    } else {
                        System.out.println(target + ": not found");
                    }
                }
            } else if (cmd.equals("echo")) {
                List<String> echoArgs = parts.subList(1, parts.size());
                System.out.println(String.join(" ", echoArgs));
            } else if (cmd.equals("exit")) {
                break;
            } else {
                String found = findInPath(cmd);
                if (found != null) {
                    new ProcessBuilder(parts).directory(new File(currentDir)).inheritIO().start().waitFor();
                } else {
                    System.out.println(input + ": command not found");
                }
            }
        }
    }

    private static List<String> parseArgs(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (c == '\\' && !inSingleQuotes) {
                if (i + 1 < input.length()) {
                    char next = input.charAt(i + 1);
                    if (inDoubleQuotes) {
                        if (next == '\\' || next == '"' || next == '$' || next == '\n') {
                            current.append(next);
                            i++;
                            continue;
                        }
                    } else {
                        current.append(next);
                        i++;
                        continue;
                    }
                }
            }

            if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
            } else if ((c == ' ' || c == '\t') && !inSingleQuotes && !inDoubleQuotes) {
                if (current.length() > 0) {
                    args.add(current.toString());
                    current = new StringBuilder();
                }
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) {
            args.add(current.toString());
        }
        return args;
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