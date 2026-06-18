import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        String line;
        while (true) {
            System.out.print("$ ");
            System.out.flush();
            line = reader.readLine();
            if (line == null) {
                break;
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            execute(line);
        }
    }

    private static void execute(String line) {
        List<String> tokens = tokenize(line);

        String stdoutFile = null;
        String stderrFile = null;
        int firstRedirect = -1;
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i);
            if (t.equals("2>") && i + 1 < tokens.size()) {
                stderrFile = tokens.get(i + 1);
                if (firstRedirect == -1) firstRedirect = i;
                i++;
            } else if ((t.equals(">") || t.equals("1>")) && i + 1 < tokens.size()) {
                stdoutFile = tokens.get(i + 1);
                if (firstRedirect == -1) firstRedirect = i;
                i++;
            }
        }

        List<String> commandTokens;
        if (firstRedirect != -1) {
            commandTokens = new ArrayList<>(tokens.subList(0, firstRedirect));
        } else {
            commandTokens = tokens;
        }

        if (commandTokens.isEmpty()) {
            if (stdoutFile != null) createFile(stdoutFile);
            if (stderrFile != null) createFile(stderrFile);
            return;
        }

        String program = commandTokens.get(0);
        if (program.equals("exit")) {
            int code = commandTokens.size() > 1 ? Integer.parseInt(commandTokens.get(1)) : 0;
            System.exit(code);
        }

        if (program.equals("echo")) {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < commandTokens.size(); i++) {
                if (i > 1) sb.append(" ");
                sb.append(commandTokens.get(i));
            }
            sb.append("\n");
            writeStdout(sb.toString(), stdoutFile);
            if (stderrFile != null) createFile(stderrFile);
            return;
        }

        if (program.equals("type")) {
            if (commandTokens.size() < 2) {
                if (stdoutFile != null) createFile(stdoutFile);
                if (stderrFile != null) createFile(stderrFile);
                return;
            }
            String arg = commandTokens.get(1);
            String builtinPath = checkBuiltin(arg);
            if (builtinPath != null) {
                writeStdout(arg + " is a shell builtin\n", stdoutFile);
            } else {
                String path = findInPath(arg);
                if (path != null) {
                    writeStdout(arg + " is " + path + "\n", stdoutFile);
                } else {
                    if (stderrFile != null) {
                        createFile(stderrFile);
                    }
                    System.err.println(arg + ": not found");
                    if (stdoutFile != null) createFile(stdoutFile);
                }
            }
            if (stderrFile != null) createFile(stderrFile);
            return;
        }

        if (program.equals("pwd")) {
            writeStdout(System.getProperty("user.dir") + "\n", stdoutFile);
            if (stderrFile != null) createFile(stderrFile);
            return;
        }

        if (program.equals("cd")) {
            if (commandTokens.size() < 2) {
                if (stdoutFile != null) createFile(stdoutFile);
                if (stderrFile != null) createFile(stderrFile);
                return;
            }
            String target = expandTilde(commandTokens.get(1));
            File dir = new File(target);
            if (!dir.isAbsolute()) {
                dir = new File(System.getProperty("user.dir"), target);
            }
            if (dir.isDirectory()) {
                System.setProperty("user.dir", dir.getAbsolutePath());
            } else {
                System.err.println("cd: " + commandTokens.get(1) + ": No such file or directory");
            }
            if (stdoutFile != null) createFile(stdoutFile);
            if (stderrFile != null) createFile(stderrFile);
            return;
        }

        ProcessBuilder pb = new ProcessBuilder(commandTokens);
        pb.directory(new File(System.getProperty("user.dir")));
        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);

        if (stdoutFile != null) {
            File outFile = ensureFile(stdoutFile);
            if (outFile != null) {
                pb.redirectOutput(outFile);
            } else {
                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
            }
        } else {
            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        }

        if (stderrFile != null) {
            File errFile = ensureFile(stderrFile);
            if (errFile != null) {
                pb.redirectError(errFile);
            } else {
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            }
        } else {
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        }

        try {
            Process process = pb.start();
            process.waitFor();
        } catch (IOException | InterruptedException e) {
            System.err.println(commandTokens.get(0) + ": " + e.getMessage());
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

    private static void writeStdout(String content, String stdoutFile) {
        if (stdoutFile != null) {
            File f = ensureFile(stdoutFile);
            try (java.io.FileWriter w = new java.io.FileWriter(f, false)) {
                w.write(content);
            } catch (IOException e) {
                System.err.println(stdoutFile + ": " + e.getMessage());
            }
        } else {
            System.out.print(content);
        }
    }

    private static void createFile(String path) {
        ensureFile(path);
    }

    private static String expandTilde(String path) {
        String home = System.getenv("HOME");
        if (home == null) home = System.getProperty("user.home");
        if (path.equals("~")) {
            return home;
        }
        if (path.startsWith("~/")) {
            return home + path.substring(1);
        }
        return path;
    }

    private static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingle = false;
        boolean inDouble = false;
        boolean escaped = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaped) {
                current.append(c);
                escaped = false;
                continue;
            }
            if (c == '\\' && !inSingle) {
                escaped = true;
                continue;
            }
            if (c == '\'' && !inDouble) {
                inSingle = !inSingle;
                continue;
            }
            if (c == '"' && !inSingle) {
                inDouble = !inDouble;
                continue;
            }
            if (!inSingle && !inDouble && Character.isWhitespace(c)) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                continue;
            }
            current.append(c);
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    private static String checkBuiltin(String name) {
        if (name.equals("echo") || name.equals("exit") || name.equals("type")
                || name.equals("pwd") || name.equals("cd")) {
            return name;
        }
        return null;
    }

    private static String findInPath(String name) {
        if (name.contains("/")) {
            File f = new File(name);
            if (f.exists() && f.canExecute()) {
                return f.getAbsolutePath();
            }
            return null;
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        for (String dir : pathEnv.split(":")) {
            if (dir.isEmpty()) continue;
            File f = new File(dir, name);
            if (f.exists() && f.canExecute()) {
                return f.getAbsolutePath();
            }
        }
        return null;
    }
}
