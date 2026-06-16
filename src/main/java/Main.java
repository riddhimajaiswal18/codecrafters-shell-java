import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    static File currentDirectory = new File(System.getProperty("user.dir"));

    static class BackgroundJob {
        int javaJobNumber;
        long pid; // Can track the lead or tail process PID
        String command;
        String status;
        List<Process> pipelineProcesses;

        BackgroundJob(int javaJobNumber, long pid, String command, List<Process> pipelineProcesses) {
            this.javaJobNumber = javaJobNumber;
            this.pid = pid;
            this.command = command;
            this.status = "Running";
            this.pipelineProcesses = pipelineProcesses;
        }

        // A pipeline is alive if any of its constituent processes are still alive
        boolean isAlive() {
            for (Process p : pipelineProcesses) {
                if (p.isAlive()) {
                    return true;
                }
            }
            return false;
        }
    }

    static List<BackgroundJob> activeJobs = new ArrayList<>();

    private static int getSmallestAvailableJobNumber() {
        int candidate = 1;
        while (true) {
            boolean taken = false;
            for (BackgroundJob job : activeJobs) {
                if (job.javaJobNumber == candidate) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                return candidate;
            }
            candidate++;
        }
    }

    private static void updateJobStatuses() {
        for (BackgroundJob job : activeJobs) {
            if (job.status.equals("Running") && !job.isAlive()) {
                job.status = "Done";
                if (job.command.endsWith(" &")) {
                    job.command = job.command.substring(0, job.command.length() - 2);
                }
            }
        }
    }

    private static void printAndReapJobs(boolean onlyPrintDone) {
        updateJobStatuses();
        
        int numJobs = activeJobs.size();
        List<BackgroundJob> jobsToRemove = new ArrayList<>();

        for (int i = 0; i < numJobs; i++) {
            BackgroundJob job = activeJobs.get(i);
            boolean isDone = job.status.equals("Done");

            char marker = ' ';
            if (i == numJobs - 1) {
                marker = '+';
            } else if (i == numJobs - 2) {
                marker = '-';
            }

            String paddedStatus = String.format("%-24s", job.status);
            String line = "[" + job.javaJobNumber + "]" + marker + "  " + paddedStatus + job.command;

            if (onlyPrintDone) {
                if (isDone) {
                    System.out.println(line);
                    jobsToRemove.add(job);
                }
            } else {
                System.out.println(line);
                if (isDone) {
                    jobsToRemove.add(job);
                }
            }
        }

        activeJobs.removeAll(jobsToRemove);
    }

    public static File findExecutable(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;
        String[] paths = pathEnv.split(File.pathSeparator);
        for (String path : paths) {
            File file = new File(path, command);
            if (file.exists() && file.canExecute()) {
                return file;
            }
        }
        return null;
    }

    public static List<String> parseCommand(String input) {
        List<String> arguments = new ArrayList<>();
        StringBuilder currentWord = new StringBuilder();
        boolean insideSingleQuotes = false;
        boolean insideDoubleQuotes = false;
        boolean escaped = false;

        for (int i = 0; i < input.length(); i++) {
            char currentChar = input.charAt(i);
            if (escaped) {
                currentWord.append(currentChar);
                escaped = false;
            } else if (insideDoubleQuotes && currentChar == '\\' && i + 1 < input.length()) {
                char nextChar = input.charAt(i + 1);
                if (nextChar == '"' || nextChar == '\\' || nextChar == '$' || nextChar == '`') {
                    currentWord.append(nextChar);
                    i++;
                } else {
                    currentWord.append('\\');
                }
            } else if (currentChar == '\\' && !insideSingleQuotes && !insideDoubleQuotes) {
                escaped = true;
            } else if (currentChar == '\'' && !insideDoubleQuotes) {
                insideSingleQuotes = !insideSingleQuotes;
            } else if (currentChar == '"' && !insideSingleQuotes) {
                insideDoubleQuotes = !insideDoubleQuotes;
            } else if (Character.isWhitespace(currentChar) && !insideSingleQuotes && !insideDoubleQuotes) {
                if (currentWord.length() > 0) {
                    arguments.add(currentWord.toString());
                    currentWord.setLength(0);
                }
            } else {
                currentWord.append(currentChar);
            }
        }
        if (currentWord.length() > 0) {
            arguments.add(currentWord.toString());
        }
        return arguments;
    }

    private static void runWithRedirect(Runnable action, String outPath, boolean appendOut, String errPath, boolean appendErr) throws Exception {
        PrintStream originalOut = System.out;
        PrintStream originalErr = System.err;
        FileOutputStream fosOut = null;
        FileOutputStream fosErr = null;
        PrintStream psOut = null;
        PrintStream psErr = null;

        try {
            if (outPath != null) {
                File outFile = new File(outPath);
                if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
                fosOut = new FileOutputStream(outFile, appendOut);
                psOut = new PrintStream(fosOut);
                System.setOut(psOut);
            }
            if (errPath != null) {
                File errFile = new File(errPath);
                if (errFile.getParentFile() != null) errFile.getParentFile().mkdirs();
                fosErr = new FileOutputStream(errFile, appendErr);
                psErr = new PrintStream(fosErr);
                System.setErr(psErr);
            }

            action.run();
            System.out.flush();
            System.err.flush();
        } finally {
            if (psOut != null) psOut.close();
            if (fosOut != null) fosOut.close();
            if (psErr != null) psErr.close();
            if (fosErr != null) fosErr.close();
            System.setOut(originalOut);
            System.setErr(originalErr);
        }
    }

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            printAndReapJobs(true);

            System.out.print("$ ");
            if (!scanner.hasNextLine()) break;
            String input = scanner.nextLine().trim();
            if (input.isEmpty()) continue;
            if (input.equals("exit")) break;

            List<String> tokens = parseCommand(input);
            boolean isBackground = false;
            if (!tokens.isEmpty() && tokens.get(tokens.size() - 1).equals("&")) {
                isBackground = true;
                tokens.remove(tokens.size() - 1);
            }

            // Check if there is a pipe token '|' in the parsed arguments
            int pipeIndex = -1;
            for (int i = 0; i < tokens.size(); i++) {
                if (tokens.get(i).equals("|")) {
                    pipeIndex = i;
                    break;
                }
            }

            if (pipeIndex != -1) {
                // Split the tokens into command 1 and command 2
                List<String> leftTokens = tokens.subList(0, pipeIndex);
                List<String> rightTokens = tokens.subList(pipeIndex + 1, tokens.size());

                // Parse redirections for Command 1 (Left side)
                String leftOutFile = null;
                boolean leftAppendOut = false;
                List<String> leftCmd = new ArrayList<>();
                for (int i = 0; i < leftTokens.size(); i++) {
                    String t = leftTokens.get(i);
                    if (t.equals(">") || t.equals("1>")) {
                        if (i + 1 < leftTokens.size()) { leftOutFile = leftTokens.get(i + 1); leftAppendOut = false; i++; }
                    } else if (t.equals(">>") || t.equals("1>>")) {
                        if (i + 1 < leftTokens.size()) { leftOutFile = leftTokens.get(i + 1); leftAppendOut = true; i++; }
                    } else {
                        leftCmd.add(t);
                    }
                }

                // Parse redirections for Command 2 (Right side)
                String rightOutFile = null;
                boolean rightAppendOut = false;
                List<String> rightCmd = new ArrayList<>();
                for (int i = 0; i < rightTokens.size(); i++) {
                    String t = rightTokens.get(i);
                    if (t.equals(">") || t.equals("1>")) {
                        if (i + 1 < rightTokens.size()) { rightOutFile = rightTokens.get(i + 1); rightAppendOut = false; i++; }
                    } else if (t.equals(">>") || t.equals("1>>")) {
                        if (i + 1 < rightTokens.size()) { rightOutFile = rightTokens.get(i + 1); rightAppendOut = true; i++; }
                    } else {
                        rightCmd.add(t);
                    }
                }

                if (leftCmd.isEmpty() || rightCmd.isEmpty()) continue;

                ProcessBuilder pb1 = new ProcessBuilder(leftCmd).directory(currentDirectory);
                ProcessBuilder pb2 = new ProcessBuilder(rightCmd).directory(currentDirectory);

                // Configure standard I/O inheritance for endpoints
                pb1.redirectInput(ProcessBuilder.Redirect.INHERIT);
                pb1.redirectError(ProcessBuilder.Redirect.INHERIT);
                pb2.redirectError(ProcessBuilder.Redirect.INHERIT);

                if (rightOutFile != null) {
                    File outF = new File(rightOutFile);
                    if (outF.getParentFile() != null) outF.getParentFile().mkdirs();
                    pb2.redirectOutput(rightAppendOut ? ProcessBuilder.Redirect.appendTo(outF) : ProcessBuilder.Redirect.to(outF));
                } else {
                    pb2.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                }

                List<ProcessBuilder> pipelineBuilders = List.of(pb1, pb2);
                List<Process> pipelineProcesses = ProcessBuilder.startPipeline(pipelineBuilders);

                if (isBackground) {
                    long leadPid = pipelineProcesses.get(0).pid();
                    int assignedJobNumber = getSmallestAvailableJobNumber();
                    System.out.println("[" + assignedJobNumber + "] " + leadPid);

                    String fullCmdStr = input; // Keeps total structure string (e.g. cat file | wc &)
                    activeJobs.add(new BackgroundJob(assignedJobNumber, leadPid, fullCmdStr, pipelineProcesses));
                } else {
                    // Wait sequentially for all commands in the pipeline to terminate
                    for (Process p : pipelineProcesses) {
                        p.waitFor();
                    }
                }
                continue;
            }

            // --- Single Command Handling Block (Builtins or Executables) ---
            String outFile = null;
            String errFile = null;
            boolean appendOut = false;
            boolean appendErr = false;
            List<String> cmdTokens = new ArrayList<>();

            for (int i = 0; i < tokens.size(); i++) {
                String t = tokens.get(i);
                if (t.equals(">") || t.equals("1>")) {
                    if (i + 1 < tokens.size()) { outFile = tokens.get(i + 1); appendOut = false; i++; }
                } else if (t.equals(">>") || t.equals("1>>")) {
                    if (i + 1 < tokens.size()) { outFile = tokens.get(i + 1); appendOut = true; i++; }
                } else if (t.equals("2>")) {
                    if (i + 1 < tokens.size()) { errFile = tokens.get(i + 1); appendErr = false; i++; }
                } else if (t.equals("2>>")) {
                    if (i + 1 < tokens.size()) { errFile = tokens.get(i + 1); appendErr = true; i++; }
                } else {
                    cmdTokens.add(t);
                }
            }

            if (cmdTokens.isEmpty()) continue;
            String command = cmdTokens.get(0);

            if (command.equals("pwd")) {
                runWithRedirect(() -> {
                    try { System.out.println(currentDirectory.getCanonicalPath()); } 
                    catch (Exception e) { System.out.println(currentDirectory.getAbsolutePath()); }
                }, outFile, appendOut, errFile, appendErr);
            } else if (command.equals("cd")) {
                runWithRedirect(() -> {
                    try {
                        String path = cmdTokens.size() > 1 ? cmdTokens.get(1) : System.getenv("HOME");
                        if (path.equals("~")) path = System.getenv("HOME");
                        File newDir = path.startsWith("/") ? new File(path) : new File(currentDirectory, path);
                        newDir = newDir.getCanonicalFile();
                        if (newDir.exists() && newDir.isDirectory()) currentDirectory = newDir;
                        else System.out.println("cd: " + path + ": No such file or directory");
                    } catch (Exception e) {
                        System.out.println("cd: error tracking directory change");
                    }
                }, outFile, appendOut, errFile, appendErr);
            } else if (command.equals("echo")) {
                runWithRedirect(() -> {
                    for (int i = 1; i < cmdTokens.size(); i++) {
                        if (i > 1) System.out.print(" ");
                        System.out.print(cmdTokens.get(i));
                    }
                    System.out.println();
                }, outFile, appendOut, errFile, appendErr);
            } else if (command.equals("jobs")) {
                runWithRedirect(() -> printAndReapJobs(false), outFile, appendOut, errFile, appendErr);
            } else if (command.equals("type")) {
                runWithRedirect(() -> {
                    if (cmdTokens.size() < 2) { System.out.println("type: missing operand"); return; }
                    String target = cmdTokens.get(1);
                    if (target.equals("echo") || target.equals("exit") || target.equals("type") || target.equals("pwd") || target.equals("cd") || target.equals("jobs")) {
                        System.out.println(target + " is a shell builtin");
                    } else {
                        File executable = findExecutable(target);
                        if (executable != null) System.out.println(target + " is " + executable.getAbsolutePath());
                        else System.out.println(target + ": not found");
                    }
                }, outFile, appendOut, errFile, appendErr);
            } else {
                File executable = findExecutable(command);
                if (executable != null) {
                    ProcessBuilder processBuilder = new ProcessBuilder(cmdTokens).directory(currentDirectory);

                    if (outFile != null) {
                        File outF = new File(outFile);
                        if (outF.getParentFile() != null) outF.getParentFile().mkdirs();
                        processBuilder.redirectOutput(appendOut ? ProcessBuilder.Redirect.appendTo(outF) : ProcessBuilder.Redirect.to(outF));
                    } else {
                        processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }

                    if (errFile != null) {
                        File errF = new File(errFile);
                        if (errF.getParentFile() != null) errF.getParentFile().mkdirs();
                        processBuilder.redirectError(appendErr ? ProcessBuilder.Redirect.appendTo(errF) : ProcessBuilder.Redirect.to(errF));
                    } else {
                        processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }

                    if (isBackground && outFile == null && errFile == null) {
                        processBuilder.inheritIO();
                    }

                    Process process = processBuilder.start();

                    if (isBackground) {
                        long pid = process.pid();
                        int assignedJobNumber = getSmallestAvailableJobNumber();
                        System.out.println("[" + assignedJobNumber + "] " + pid);
                        
                        String fullCmdStr = String.join(" ", cmdTokens) + " &";
                        activeJobs.add(new BackgroundJob(assignedJobNumber, pid, fullCmdStr, List.of(process)));
                    } else {
                        process.waitFor();
                    }
                } else {
                    runWithRedirect(() -> System.out.println(command + ": command not found"), outFile, appendOut, errFile, appendErr);
                }
            }
        }
    }
}