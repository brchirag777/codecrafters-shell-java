import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static String currentDir = System.getProperty("user.dir");

    public static void main(String[] args) throws Exception {
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();

            List<String> parts = parseArgs(input);
            if (parts.isEmpty()) continue;

            String stdoutFile = null;
            String stderrFile = null;
            List<String> cmdParts = new ArrayList<>();
            for (int i = 0; i < parts.size(); i++) {
                String p = parts.get(i);
                if ((p.equals(">") || p.equals("1>")) && i + 1 < parts.size()) {
                    stdoutFile = parts.get(i + 1);
                    i++;
                } else if (p.equals("2>") && i + 1 < parts.size()) {
                    stderrFile = parts.get(i + 1);
                    i++;
                } else {
                    cmdParts.add(p);
                }
            }

            if (cmdParts.isEmpty()) continue;
            String cmd = cmdParts.get(0);

            if (cmd.equals("pwd")) {
                String output = currentDir;
                if (stdoutFile != null) {
                    writeToFile(output, stdoutFile);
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
                if (stdoutFile != null) {
                    writeToFile(output, stdoutFile);
                } else {
                    System.out.println(output);
                }
            } else if (cmd.equals("echo")) {
                List<String> echoArgs = cmdParts.subList(1, cmdParts.size());
                String output = String.join(" ", echoArgs);
                if (stdoutFile != null) {
                    writeToFile(output, stdoutFile);
                } else {
                    System.out.println(output);
                }
            } else if (cmd.equals("exit")) {
                break;
            } else {
                String found = findInPath(cmd);
                if (found != null) {
                    ProcessBuilder pb = new ProcessBuilder(cmdParts)
                        .directory(new File(currentDir))
                        .redirectInput(ProcessBuilder.Redirect.INHERIT);
                    if (stdoutFile != null) {
                        File outFile = prepareRedirectFile(stdoutFile);
                        if (outFile != null) pb.redirectOutput(outFile);
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                    if (stderrFile != null) {
                        File errFile = prepareRedirectFile(stderrFile);
                        if (errFile != null) pb.redirectError(errFile);
                    } else {
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }
                    pb.start().waitFor();
                } else {
                    System.out.println(input + ": command not found");
                }
            }
        }
    }

    private static File prepareRedirectFile(String filename) {
    try {
        File file = new File(filename);

        if (!file.isAbsolute()) {
            file = new File(currentDir, filename);
        }

        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        file.createNewFile();
        return file;
    } catch (IOException e) {
        System.out.println(filename + ": " + e.getMessage());
        return null;
    }
}

    private static void writeToFile(String content, String filename) {
    try {
        File file = new File(filename);

        if (!file.isAbsolute()) {
            file = new File(currentDir, filename);
        }

        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (FileWriter writer = new FileWriter(file)) {
            writer.write(content);
            writer.write(System.lineSeparator());
        }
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
