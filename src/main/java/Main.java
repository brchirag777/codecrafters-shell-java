import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

public class Main {
    private static String currentDir = System.getProperty("user.dir");

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();

            List<String> parts = parseArgs(input);
            if (parts.isEmpty()) continue;

            String stdoutFile = null;
            String stderrFile = null;
            boolean stdoutAppend = false;
            boolean stderrAppend = false;
            int firstRedirect = -1;
            for (int i = 0; i < parts.size(); i++) {
                String p = parts.get(i);
                if ((p.equals(">") || p.equals("1>")) && i + 1 < parts.size()) {
                    stdoutFile = parts.get(i + 1);
                    stdoutAppend = false;
                    if (firstRedirect == -1) firstRedirect = i;
                    i++;
                } else if ((p.equals(">>") || p.equals("1>>")) && i + 1 < parts.size()) {
                    stdoutFile = parts.get(i + 1);
                    stdoutAppend = true;
                    if (firstRedirect == -1) firstRedirect = i;
                    i++;
                } else if (p.equals("2>") && i + 1 < parts.size()) {
                    stderrFile = parts.get(i + 1);
                    stderrAppend = false;
                    if (firstRedirect == -1) firstRedirect = i;
                    i++;
                } else if (p.equals("2>>") && i + 1 < parts.size()) {
                    stderrFile = parts.get(i + 1);
                    stderrAppend = true;
                    if (firstRedirect == -1) firstRedirect = i;
                    i++;
                }
            }

            List<String> cmdParts = firstRedirect >= 0
                ? new ArrayList<>(parts.subList(0, firstRedirect))
                : parts;

            if (cmdParts.isEmpty()) {
                if (stdoutFile != null) ensureFile(stdoutFile);
                if (stderrFile != null) ensureFile(stderrFile);
                continue;
            }
            String cmd = cmdParts.get(0);

            if (cmd.equals("pwd")) {
                String output = currentDir;
                if (stdoutFile != null) {
                    writeToFile(output, stdoutFile, stdoutAppend);
                } else {
                    System.out.println(output);
                }
                if (stderrFile != null) ensureFile(stderrFile);
            } else if (cmd.equals("cd")) {
                if (cmdParts.size() < 2) {
                    if (stdoutFile != null) ensureFile(stdoutFile);
                    if (stderrFile != null) ensureFile(stderrFile);
                    continue;
                }
                String path = cmdParts.get(1);
                if (path.equals("~")) {
                    path = System.getenv("HOME");
                }
                File dir = new File(path);
                if (!dir.isAbsolute()) {
                    dir = new File(currentDir, path);
                }
                if (dir.isDirectory()) {
                    currentDir = normalizePath(dir.getPath());
                } else {
                    System.err.println("cd: " + cmdParts.get(1) + ": No such file or directory");
                }
                if (stdoutFile != null) ensureFile(stdoutFile);
                if (stderrFile != null) ensureFile(stderrFile);
            } else if (cmd.equals("type")) {
                if (cmdParts.size() < 2) {
                    if (stdoutFile != null) ensureFile(stdoutFile);
                    if (stderrFile != null) ensureFile(stderrFile);
                    continue;
                }
                String target = cmdParts.get(1);
                String output;
                if (target.equals("echo") || target.equals("exit") || target.equals("type") || target.equals("pwd") || target.equals("cd") || target.equals("jobs")) {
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
                    writeToFile(output, stdoutFile, stdoutAppend);
                } else {
                    System.out.println(output);
                }
                if (stderrFile != null) ensureFile(stderrFile);
            } else if (cmd.equals("echo")) {
                List<String> echoArgs = cmdParts.subList(1, cmdParts.size());
                String output = String.join(" ", echoArgs);
                if (stdoutFile != null) {
                    writeToFile(output, stdoutFile, stdoutAppend);
                } else {
                    System.out.println(output);
                }
                if (stderrFile != null) ensureFile(stderrFile);
            } else if (cmd.equals("exit")) {
                break;
            } else if (cmd.equals("jobs")) {
                // empty implementation for now
            } else {
                ProcessBuilder pb = new ProcessBuilder(cmdParts)
                    .directory(new File(currentDir));
                pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);

                if (stdoutFile != null) {
                    File f = ensureFile(stdoutFile);
                    if (stdoutAppend) {
                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(f));
                    } else {
                        pb.redirectOutput(f);
                    }
                }
                if (stderrFile != null) {
                    File f = ensureFile(stderrFile);
                    if (stderrAppend) {
                        pb.redirectError(ProcessBuilder.Redirect.appendTo(f));
                    } else {
                        pb.redirectError(f);
                    }
                }

                try {
                    pb.start().waitFor();
                } catch (IOException e) {
                    System.err.println(cmd + ": command not found");
                } catch (InterruptedException e) {
                    // ignore
                }
            }
        }
    }

    private static String normalizePath(String path) {
        String[] parts = path.split("/");
        Deque<String> stack = new ArrayDeque<>();
        for (String part : parts) {
            if (part.isEmpty() || part.equals(".")) {
                continue;
            }
            if (part.equals("..")) {
                if (!stack.isEmpty()) {
                    stack.pollLast();
                }
            } else {
                stack.addLast(part);
            }
        }
        StringBuilder result = new StringBuilder("/");
        boolean first = true;
        for (String part : stack) {
            if (!first) result.append("/");
            result.append(part);
            first = false;
        }
        return result.toString();
    }

    private static void writeToFile(String content, String filename, boolean append) {
        ensureFile(filename);
        try (FileWriter writer = new FileWriter(filename, append)) {
            writer.write(content);
            writer.write(System.lineSeparator());
        } catch (IOException e) {
            System.out.println(filename + ": " + e.getMessage());
        }
    }

    private static File ensureFile(String path) {
        File f = new File(path);
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try {
            f.createNewFile();
        } catch (IOException e) {
            // ignore
        }
        return f;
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

