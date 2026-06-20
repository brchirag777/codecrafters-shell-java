import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;

public class Main {
    private static String currentDir = System.getProperty("user.dir");
    private static List<Job> jobTable = new ArrayList<>();

    static class Job {
        int jobNum;
        Process process;
        String command;

        Job(int jobNum, Process process, String command) {
            this.jobNum = jobNum;
            this.process = process;
            this.command = command;
        }
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String input = sc.nextLine();

            List<String> parts = parseArgs(input);
            if (parts.isEmpty()) {
                checkCompletedJobs();
                continue;
            }

            boolean background = false;
            if (parts.get(parts.size() - 1).equals("&")) {
                background = true;
                parts = new ArrayList<>(parts.subList(0, parts.size() - 1));
                if (parts.isEmpty()) {
                    checkCompletedJobs();
                    continue;
                }
            }

            List<List<String>> pipelineSegments = new ArrayList<>();
            List<String> currentSeg = new ArrayList<>();
            for (String p : parts) {
                if (p.equals("|")) {
                    pipelineSegments.add(currentSeg);
                    currentSeg = new ArrayList<>();
                } else {
                    currentSeg.add(p);
                }
            }
            pipelineSegments.add(currentSeg);
            pipelineSegments.removeIf(List::isEmpty);

            if (pipelineSegments.size() > 1) {
                executePipeline(pipelineSegments, background, input);
                checkCompletedJobs();
                continue;
            }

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
                checkCompletedJobs();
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
                    checkCompletedJobs();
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
                    checkCompletedJobs();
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
                List<Integer> doneIndices = new ArrayList<>();
                for (int i = 0; i < jobTable.size(); i++) {
                    Job job = jobTable.get(i);
                    char indicator = (i == jobTable.size() - 1) ? '+'
                        : (i == jobTable.size() - 2) ? '-' : ' ';
                    boolean alive = job.process.isAlive();
                    String status = alive ? "Running" : "Done";
                    String suffix = alive ? " &" : "";
                    System.out.println(String.format("[%d]%c  %-22s  %s%s",
                        job.jobNum, indicator, status, job.command, suffix));
                    if (!alive) {
                        doneIndices.add(i);
                    }
                }
                for (int i = doneIndices.size() - 1; i >= 0; i--) {
                    jobTable.remove((int) doneIndices.get(i));
                }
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
                    Process process = pb.start();
                    if (background) {
                        int jobNum = nextJobNum();
                        System.out.println("[" + jobNum + "] " + process.pid());
                        jobTable.add(new Job(jobNum, process, String.join(" ", cmdParts)));
                    } else {
                        process.waitFor();
                    }
                } catch (IOException e) {
                    System.err.println(cmd + ": command not found");
                } catch (InterruptedException e) {
                    // ignore
                }
            }

            checkCompletedJobs();
        }
    }

    private static void checkCompletedJobs() {
        List<Integer> finishedIndices = new ArrayList<>();
        for (int i = 0; i < jobTable.size(); i++) {
            if (!jobTable.get(i).process.isAlive()) {
                finishedIndices.add(i);
            }
        }
        for (int idx : finishedIndices) {
            Job job = jobTable.get(idx);
            char indicator = (idx == jobTable.size() - 1) ? '+'
                : (idx == jobTable.size() - 2) ? '-' : ' ';
            System.out.println(String.format("[%d]%c  %-22s  %s",
                job.jobNum, indicator, "Done", job.command));
        }
        for (int i = finishedIndices.size() - 1; i >= 0; i--) {
            jobTable.remove((int) finishedIndices.get(i));
        }
    }

    private static int nextJobNum() {
        if (jobTable.isEmpty()) return 1;
        int max = 0;
        for (Job job : jobTable) {
            if (job.jobNum > max) max = job.jobNum;
        }
        return max + 1;
    }

    private static void executePipeline(List<List<String>> segments, boolean background, String originalInput) {
        int n = segments.size();
        List<Process> processes = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();
        InputStream prevStream = null;

        for (int i = 0; i < n; i++) {
            List<String> parts = segments.get(i);

            String stdoutFile = null;
            String stderrFile = null;
            boolean stdoutAppend = false;
            boolean stderrAppend = false;
            int firstRedirect = -1;
            for (int j = 0; j < parts.size(); j++) {
                String p = parts.get(j);
                if ((p.equals(">") || p.equals("1>")) && j + 1 < parts.size()) {
                    stdoutFile = parts.get(j + 1);
                    stdoutAppend = false;
                    if (firstRedirect == -1) firstRedirect = j;
                    j++;
                } else if ((p.equals(">>") || p.equals("1>>")) && j + 1 < parts.size()) {
                    stdoutFile = parts.get(j + 1);
                    stdoutAppend = true;
                    if (firstRedirect == -1) firstRedirect = j;
                    j++;
                } else if (p.equals("2>") && j + 1 < parts.size()) {
                    stderrFile = parts.get(j + 1);
                    stderrAppend = false;
                    if (firstRedirect == -1) firstRedirect = j;
                    j++;
                } else if (p.equals("2>>") && j + 1 < parts.size()) {
                    stderrFile = parts.get(j + 1);
                    stderrAppend = true;
                    if (firstRedirect == -1) firstRedirect = j;
                    j++;
                }
            }

            List<String> cmdParts = firstRedirect >= 0
                ? new ArrayList<>(parts.subList(0, firstRedirect))
                : parts;

            if (cmdParts.isEmpty()) continue;
            String cmd = cmdParts.get(0);

            if (isBuiltin(cmd)) {
                String output = executeBuiltinCapture(cmd, cmdParts);
                if (output == null) {
                    prevStream = new ByteArrayInputStream(new byte[0]);
                    continue;
                }
                if (i == n - 1) {
                    if (stdoutFile != null) {
                        writeToFile(output, stdoutFile, stdoutAppend);
                    } else {
                        System.out.println(output);
                    }
                } else {
                    prevStream = new ByteArrayInputStream(
                        (output + System.lineSeparator()).getBytes());
                }
            } else {
                ProcessBuilder pb = new ProcessBuilder(cmdParts)
                    .directory(new File(currentDir));
                pb.redirectError(ProcessBuilder.Redirect.INHERIT);

                if (i == 0) {
                    pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                } else {
                    pb.redirectInput(ProcessBuilder.Redirect.PIPE);
                }

                if (i == n - 1) {
                    if (stdoutFile != null) {
                        File f = ensureFile(stdoutFile);
                        if (stdoutAppend) {
                            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(f));
                        } else {
                            pb.redirectOutput(f);
                        }
                    } else {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }
                } else {
                    pb.redirectOutput(ProcessBuilder.Redirect.PIPE);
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
                    Process p = pb.start();
                    processes.add(p);

                    if (prevStream != null) {
                        InputStream ps = prevStream;
                        Thread t = new Thread(() -> {
                            try {
                                byte[] buf = new byte[4096];
                                int len;
                                while ((len = ps.read(buf)) != -1) {
                                    p.getOutputStream().write(buf, 0, len);
                                    p.getOutputStream().flush();
                                }
                                p.getOutputStream().close();
                            } catch (IOException e) {
                                // ignore
                            }
                        });
                        t.start();
                        threads.add(t);
                    }

                    if (i < n - 1) {
                        prevStream = p.getInputStream();
                    } else {
                        prevStream = null;
                    }
                } catch (IOException e) {
                    System.err.println(cmd + ": command not found");
                    break;
                }
            }
        }

        for (Thread t : threads) {
            try { t.join(); } catch (InterruptedException e) { }
        }

        if (background && !processes.isEmpty()) {
            Process lastProcess = processes.get(processes.size() - 1);
            int jobNum = nextJobNum();
            System.out.println("[" + jobNum + "] " + lastProcess.pid());
            jobTable.add(new Job(jobNum, lastProcess, originalInput));
        } else {
            for (Process p : processes) {
                try { p.waitFor(); } catch (InterruptedException e) { }
            }
        }
    }

    private static boolean isBuiltin(String cmd) {
        return cmd.equals("echo") || cmd.equals("exit") || cmd.equals("type")
            || cmd.equals("pwd") || cmd.equals("cd") || cmd.equals("jobs");
    }

    private static String executeBuiltinCapture(String cmd, List<String> cmdParts) {
        if (cmd.equals("echo")) {
            return String.join(" ", cmdParts.subList(1, cmdParts.size()));
        } else if (cmd.equals("pwd")) {
            return currentDir;
        } else if (cmd.equals("type")) {
            if (cmdParts.size() < 2) return "";
            String target = cmdParts.get(1);
            if (isBuiltin(target)) {
                return target + " is a shell builtin";
            } else {
                String found = findInPath(target);
                if (found != null) {
                    return target + " is " + found;
                } else {
                    return target + ": not found";
                }
            }
        }
        return null;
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
