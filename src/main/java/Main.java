import java.io.File;
import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class Main {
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

    private static List<String> parseArguments(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean dynamicArgBuilder = false;

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false;
                } else {
                    currentArg.append(c);
                }
            } else if (inDoubleQuotes) {
                if (c == '"') {
                    inDoubleQuotes = false;
                } else if (c == '\\') {
                    if (i + 1 < input.length()) {
                        char nextChar = input.charAt(i + 1);
                        if (nextChar == '"' || nextChar == '\\' || nextChar == '$' || nextChar == '`') {
                            currentArg.append(nextChar);
                            i++;
                        } else {
                            currentArg.append(c);
                        }
                    } else {
                        currentArg.append(c);
                    }
                } else {
                    currentArg.append(c);
                }
            } else {
                if (c == '\\') {
                    if (i + 1 < input.length()) {
                        i++; 
                        currentArg.append(input.charAt(i)); 
                        dynamicArgBuilder = true;
                    }
                } else if (c == '\'') {
                    inSingleQuotes = true;
                    dynamicArgBuilder = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    dynamicArgBuilder = true;
                } else if (c == ' ') {
                    if (dynamicArgBuilder) {
                        args.add(currentArg.toString());
                        currentArg.setLength(0);
                        dynamicArgBuilder = false;
                    }
                } else {
                    currentArg.append(c);
                    dynamicArgBuilder = true;
                }
            }
        }
        
        if (dynamicArgBuilder || inSingleQuotes || inDoubleQuotes) {
            args.add(currentArg.toString());
        }

        return args;
    }

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        String currentDirectory = System.getProperty("user.dir");

        while (true) {
            System.out.print("$ ");

            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                continue;
            }

            if (input.equals("exit")) {
                break;
            }

            List<String> parsedTokens = parseArguments(input);
            if (parsedTokens.isEmpty()) continue;

            // 1. Tracks paths for BOTH stdout and stderr redirections
            String stdoutFile = null;
            String stderrFile = null;
            int redirectIndex = -1;
            
            for (int i = 0; i < parsedTokens.size(); i++) {
                String token = parsedTokens.get(i);
                if (token.equals(">") || token.equals("1>")) {
                    if (i + 1 < parsedTokens.size()) {
                        stdoutFile = parsedTokens.get(i + 1);
                        redirectIndex = i;
                        break;
                    }
                } else if (token.equals("2>")) {
                    if (i + 1 < parsedTokens.size()) {
                        stderrFile = parsedTokens.get(i + 1);
                        redirectIndex = i;
                        break;
                    }
                }
            }

            // Strip out the redirection operators from argument execution paths
            List<String> commandTokens = parsedTokens;
            if (redirectIndex != -1) {
                commandTokens = parsedTokens.subList(0, redirectIndex);
            }

            if (commandTokens.isEmpty()) continue;
            String command = commandTokens.get(0);

            // 2. Setup standard IO stream capturing proxies for Shell Builtins
            PrintStream originalOut = System.out;
            PrintStream originalErr = System.err;
            PrintStream fileOut = null;
            PrintStream fileErr = null;

            if (stdoutFile != null) {
                File file = new File(stdoutFile);
                if (file.getParentFile() != null) file.getParentFile().mkdirs();
                fileOut = new PrintStream(file);
                System.setOut(fileOut);
            }
            if (stderrFile != null) {
                File file = new File(stderrFile);
                if (file.getParentFile() != null) file.getParentFile().mkdirs();
                fileErr = new PrintStream(file);
                System.setErr(fileErr);
            }

            try {
                if (command.equals("pwd")) {
                    System.out.println(currentDirectory);
                }

                else if (command.equals("echo")) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 1; i < commandTokens.size(); i++) {
                        sb.append(commandTokens.get(i));
                        if (i < commandTokens.size() - 1) {
                            sb.append(" ");
                        }
                    }
                    System.out.println(sb.toString());
                }

                else if (command.equals("cd")) {
                    String targetPath = commandTokens.size() > 1 ? commandTokens.get(1) : "~";
                    Path newPath;

                    if (targetPath.equals("~")) {
                        String homeDir = System.getenv("HOME");
                        newPath = Paths.get(homeDir);
                    } else if (targetPath.startsWith("~/")) {
                        String homeDir = System.getenv("HOME");
                        targetPath = homeDir + targetPath.substring(1);
                        newPath = Paths.get(targetPath);
                    } else if (targetPath.startsWith("/")) {
                        newPath = Paths.get(targetPath);
                    } else {
                        newPath = Paths.get(currentDirectory).resolve(targetPath);
                    }

                    newPath = newPath.normalize();
                    File targetDir = newPath.toFile();

                    if (targetDir.exists() && targetDir.isDirectory()) {
                        currentDirectory = targetDir.getAbsolutePath();
                    } else {
                        System.err.println("cd: " + targetPath + ": No such file or directory");
                    }
                }

                else if (command.equals("type")) {
                    if (commandTokens.size() < 2) {
                        System.out.println("type: missing operand");
                        continue;
                    }
                    String commandToCheck = commandTokens.get(1);

                    if (commandToCheck.equals("echo")
                            || commandToCheck.equals("exit")
                            || commandToCheck.equals("type")
                            || commandToCheck.equals("pwd")
                            || commandToCheck.equals("cd")) {

                        System.out.println(commandToCheck + " is a shell builtin");

                    } else {
                        File executable = findExecutable(commandToCheck);
                        if (executable != null) {
                            System.out.println(commandToCheck + " is " + executable.getAbsolutePath());
                        } else {
                            System.out.println(commandToCheck + ": not found");
                        }
                    }
                }

                else {
                    File executable = findExecutable(command);

                    if (executable != null) {
                        ProcessBuilder pb = new ProcessBuilder(commandTokens);
                        pb.directory(new File(currentDirectory));
                        
                        // 3. Handle explicit external output streams via ProcessBuilder routing rules
                        if (stdoutFile != null) {
                            pb.redirectOutput(new File(stdoutFile));
                        } else {
                            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }

                        if (stderrFile != null) {
                            pb.redirectError(new File(stderrFile));
                        } else {
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }

                        Process process = pb.start();
                        process.waitFor();
                    } else {
                        System.err.println(command + ": command not found");
                    }
                }
            } finally {
                // 4. Always restore default stream configuration contexts inside finally clauses
                if (fileOut != null) fileOut.close();
                if (fileErr != null) fileErr.close();
                System.setOut(originalOut);
                System.setErr(originalErr);
            }
        }

        scanner.close();
    }
}