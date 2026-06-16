import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    static File currentDirectory = new File(System.getProperty("user.dir"));

    static class BackgroundJob {
        int jobNumber;
        long pid;
        String command;
        String status;
        Process process;

        BackgroundJob(int jobNumber, long pid, String command, Process process) {
            this.jobNumber = jobNumber;
            this.pid = pid;
            this.command = command;
            this.status = "Running";
            this.process = process;
        }
    }

    static List<BackgroundJob> activeJobs = new ArrayList<>();

    // Helper to find the smallest positive integer not currently used as a job number
    private static int getSmallestAvailableJobNumber() {
        int candidate = 1;
        while (true) {
            boolean taken = false;
            for (BackgroundJob job : activeJobs) {
                if (job.jobNumber == candidate) {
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

    // Updates the states of finished jobs without printing them prematurely
    private static void updateJobStatuses() {
        for (BackgroundJob job : activeJobs) {
            if (job.status.equals("Running") && !job.process.isAlive()) {
                job.status = "Done";
                if (job.command.endsWith(" &")) {
                    job.command = job.command.substring(0, job.command.length() - 2);
                }
            }
        }
    }

    // Prints the entire current table (both Running and newly Done) and reaps the Done ones
    private static void printAndReapJobs(boolean onlyPrintDone) {
        updateJobStatuses();
        
        int numJobs = activeJobs.size();
        List<BackgroundJob> jobsToRemove = new ArrayList<>();

        for (int i = 0; i < numJobs; i++) {
            BackgroundJob job = activeJobs.get(i);
            boolean isDone = job.status.equals("Done");

            // Define markers based on their current tracking index 
            char marker = ' ';
            if (i == numJobs - 1) {
                marker = '+';
            } else if (i == numJobs - 2) {
                marker = '-';
            }

            String paddedStatus = String.format("%-24s", job.status);
            String line = "[" + job.jobNumber + "]" + marker + "  " + paddedStatus + job.command;

            if (onlyPrintDone) {
                // For automatic reaping before a prompt, only print if it just finished
                if (isDone) {
                    System.out.println(line);
                    jobsToRemove.add(job);
                }
            } else {
                // For the 'jobs' builtin, print everything in sequential order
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
            // Automatic prompt reaping: pass true to only print newly "Done" lines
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

            String outFile = null;
            String errFile = null;
            boolean appendOut = false;
            boolean appendErr = false;
            List<String> cmdTokens = new ArrayList<>();

            for (int i = 0; i < tokens.size(); i++) {
                String t = tokens.get(i);
                if (t.equals(">") || t.equals("1>")) {
                    if (i + 1 < tokens.size()) {
                        outFile = tokens.get(i + 1);
                        appendOut = false;
                        i++;
                    }
                } else if (t.equals(">>") || t.equals("1>>")) {
                    if (i + 1 < tokens.size()) {
                        outFile = tokens.get(i + 1);
                        appendOut = true;
                        i++;
                    }
                } else if (t.equals("2>")) {
                    if (i + 1 < tokens.size()) {
                        errFile = tokens.get(i + 1);
                        appendErr = false;
                        i++;
                    }
                } else if (t.equals("2>>")) {
                    if (i + 1 < tokens.size()) {
                        errFile = tokens.get(i + 1);
                        appendErr = true;
                        i++;
                    }
                } else {
                    cmdTokens.add(t);
                }
            }

            if (cmdTokens.isEmpty()) continue;
            String command = cmdTokens.get(0);

            if (command.equals("pwd")) {
                runWithRedirect(() -> {
                    try {
                        System.out.println(currentDirectory.getCanonicalPath());
                    } catch (Exception e) {
                        System.out.println(currentDirectory.getAbsolutePath());
                    }
                }, outFile, appendOut, errFile, appendErr);
            } else if (command.equals("cd")) {
                runWithRedirect(() -> {
                    try {
                        String path = cmdTokens.size() > 1 ? cmdTokens.get(1) : System.getenv("HOME");
                        if (path.equals("~")) {
                            path = System.getenv("HOME");
                        }
                        File newDir = path.startsWith("/") ? new File(path) : new File(currentDirectory, path);
                        newDir = newDir.getCanonicalFile();
                        if (newDir.exists() && newDir.isDirectory()) {
                            currentDirectory = newDir;
                        } else {
                            System.out.println("cd: " + path + ": No such file or directory");
                        }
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
                runWithRedirect(() -> {
                    // pass false to output everything sequentially, then reap the "Done" ones
                    printAndReapJobs(false);
                }, outFile, appendOut, errFile, appendErr);
            } else if (command.equals("type")) {
                runWithRedirect(() -> {
                    if (cmdTokens.size() < 2) {
                        System.out.println("type: missing operand");
                        return;
                    }
                    String target = cmdTokens.get(1);
                    if (target.equals("echo") || target.equals("exit") || target.equals("type") || target.equals("pwd") || target.equals("cd") || target.equals("jobs")) {
                        System.out.println(target + " is a shell builtin");
                    } else {
                        File executable = findExecutable(target);
                        if (executable != null) {
                            System.out.println(target + " is " + executable.getAbsolutePath());
                        } else {
                            System.out.println(target + ": not found");
                        }
                    }
                }, outFile, appendOut, errFile, appendErr);
            } else {
                File executable = findExecutable(command);
                if (executable != null) {
                    ProcessBuilder processBuilder = new ProcessBuilder(cmdTokens);
                    processBuilder.directory(currentDirectory);

                    if (outFile != null) {
                        File outF = new File(outFile);
                        if (outF.getParentFile() != null) outF.getParentFile().mkdirs();
                        if (appendOut) {
                            processBuilder.redirectOutput(ProcessBuilder.Redirect.appendTo(outF));
                        } else {
                            processBuilder.redirectOutput(outF);
                        }
                    } else {
                        processBuilder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }

                    if (errFile != null) {
                        File errF = new File(errFile);
                        if (errF.getParentFile() != null) errF.getParentFile().mkdirs();
                        if (appendErr) {
                            processBuilder.redirectError(ProcessBuilder.Redirect.appendTo(errF));
                        } else {
                            processBuilder.redirectError(errF);
                        }
                    } else {
                        processBuilder.redirectError(ProcessBuilder.Redirect.INHERIT);
                    }

                    if (isBackground && outFile == null && errFile == null) {
                        processBuilder.inheritIO();
                    }

                    Process process = processBuilder.start();

                    if (isBackground) {
                        long pid = process.pid();
                        
                        // Dynamically calculate the lowest unassigned index 
                        int assignedJobNumber = getSmallestAvailableJobNumber();
                        System.out.println("[" + assignedJobNumber + "] " + pid);
                        
                        String fullCmdStr = String.join(" ", cmdTokens) + " &";
                        activeJobs.add(new BackgroundJob(assignedJobNumber, pid, fullCmdStr, process));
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