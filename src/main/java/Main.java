import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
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

            int redirectIndex = -1;
            String redirectFile = null;
            for (int i = 0; i < parts.size(); i++) {
                String p = parts.get(i);
                if (p.equals(">") || p.equals("1>")) {
                    redirectIndex = i;
                    if (i + 1 < parts.size()) {
                        redirectFile = parts.get(i + 1);
                    }
                    break;
                }
            }

            List<String> cmdParts = redirectIndex >= 0
                ? parts.subList(0, redirectIndex)
                : parts;

            if (cmdParts.isEmpty()) continue;
            String cmd = cmdParts.get(0);

            if (cmd.equals("pwd")) {
                String output = currentDir;
                if (redirectFile != null) {
                    writeToFile(output, redirectFile);
                } else {
                    System.out.println(output);
                }
            } else if (cmd.equals("cd")) {
                if (cmdParts.size() < 2) continue;
                String path = cmdParts.get(1);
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
                    System.out.println("cd: " + cmdParts.get(1) + ": No such file or directory");
                }
            } else if (cmd.equals("type")) {
                if (cmdParts.size() < 2) continue;
                String target = cmdParts.get(1);
                String output;
                if (target.equals("echo") || target.equals("exit") || target.equals("type") || target.equals("pwd") || target.equals("cd")) {
                    output = target + " is a shell builtin";
                } else {
                    String found = findInPath(target);
                    if (found != null) {
                        output = target + " is " + found;
                    } else {
                        output = target + ": not found";
                    }
                }
                if (redirectFile != null) {
                    writeToFile(output, redirectFile);
                } else {
                    System.out.println(output);
                }
            } else if (cmd.equals("echo")) {
                List<String> echoArgs = cmdParts.subList(1, cmdParts.size());
                String output = String.join(" ", echoArgs);
                if (redirectFile != null) {
                    writeToFile(output, redirectFile);
                } else {
                    System.out.println(output);
                }
            } else if (cmd.equals("exit")) {
                break;
            } else {
                String found = findInPath(cmd);
                if (found != null) {
                    ProcessBuilder pb = new ProcessBuilder(cmdParts)
                        .directory(new File(currentDir));
                    if (redirectFile != null) {
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        pb.redirectOutput(new File(redirectFile));
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    } else {
                        pb.inheritIO();
                    }
                    pb.start().waitFor();
                } else {
                    System.out.println(input + ": command not found");
                }
            }
        }
    }

    private static void writeToFile(String content, String filename) {
        try (FileWriter writer = new FileWriter(filename)) {
            writer.write(content);
            writer.write(System.lineSeparator());
        } catch (IOException e) {
            System.out.println(filename + ": " + e.getMessage());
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