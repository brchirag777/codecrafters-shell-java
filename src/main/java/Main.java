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

        String stderrFile = null;
        int redirectIndex = -1;
        for (int i = 0; i < tokens.size(); i++) {
            if (tokens.get(i).equals("2>")) {
                stderrFile = tokens.get(i + 1);
                redirectIndex = i;
                break;
            }
        }

        List<String> commandTokens;
        if (redirectIndex != -1) {
            commandTokens = new ArrayList<>(tokens.subList(0, redirectIndex));
        } else {
            commandTokens = tokens;
        }

        if (commandTokens.isEmpty()) {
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
            System.out.println(sb.toString());
            if (stderrFile != null) {
                createFile(stderrFile);
            }
            return;
        }

        if (program.equals("type")) {
            if (commandTokens.size() < 2) {
                if (stderrFile != null) {
                    createFile(stderrFile);
                }
                return;
            }
            String arg = commandTokens.get(1);
            String builtinPath = checkBuiltin(arg);
            if (builtinPath != null) {
                System.out.println(arg + " is a shell builtin");
            } else {
                String path = findInPath(arg);
                if (path != null) {
                    System.out.println(arg + " is " + path);
                } else {
                    System.err.println(arg + ": not found");
                }
            }
            if (stderrFile != null) {
                createFile(stderrFile);
            }
            return;
        }

        if (program.equals("pwd")) {
            System.out.println(System.getProperty("user.dir"));
            if (stderrFile != null) {
                createFile(stderrFile);
            }
            return;
        }

        if (program.equals("cd")) {
            if (commandTokens.size() < 2) {
                if (stderrFile != null) {
                    createFile(stderrFile);
                }
                return;
            }
            File dir = new File(commandTokens.get(1));
            if (!dir.isAbsolute()) {
                dir = new File(System.getProperty("user.dir"), commandTokens.get(1));
            }
            if (dir.isDirectory()) {
                System.setProperty("user.dir", dir.getAbsolutePath());
            } else {
                System.err.println("cd: " + commandTokens.get(1) + ": No such file or directory");
            }
            if (stderrFile != null) {
                createFile(stderrFile);
            }
            return;
        }

        ProcessBuilder pb = new ProcessBuilder(commandTokens);
        pb.directory(new File(System.getProperty("user.dir")));
        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);

        if (stderrFile != null) {
            File errFile = new File(stderrFile);
            File parent = errFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            try {
                errFile.createNewFile();
            } catch (IOException e) {
                // ignore
            }
            pb.redirectError(errFile);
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

    private static void createFile(String path) {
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
