import java.io.File;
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

    // Enhanced helper method to parse arguments, respecting quotes and backslash escapes
    private static List<String> parseArguments(String input) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean dynamicArgBuilder = false; // Tracks if we are currently building an argument token

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false; // Close single quote
                } else {
                    currentArg.append(c);
                }
            } else if (inDoubleQuotes) {
                if (c == '"') {
                    inDoubleQuotes = false; // Close double quote
                } else {
                    currentArg.append(c);
                }
            } else {
                // Handle backslash escape outside of quotes
                if (c == '\\') {
                    // Check if there's a character following the backslash to escape
                    if (i + 1 < input.length()) {
                        i++; // Skip ahead to the next character
                        currentArg.append(input.charAt(i)); // Append it literally
                        dynamicArgBuilder = true;
                    }
                } else if (c == '\'') {
                    inSingleQuotes = true;
                    dynamicArgBuilder = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    dynamicArgBuilder = true;
                } else if (c == ' ') {
                    // Space outside of quotes acts as a delimiter
                    if (dynamicArgBuilder) {
                        args.add(currentArg.toString());
                        currentArg.setLength(0);
                        dynamicArgBuilder = false;
                    }
                } else {
                    // Regular character outside of any quotes
                    currentArg.append(c);
                    dynamicArgBuilder = true;
                }
            }
        }
        
        // Add the final argument token if one was being built
        if (dynamicArgBuilder) {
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
            
            String command = parsedTokens.get(0);

            if (command.equals("pwd")) {
                System.out.println(currentDirectory);
            }

            else if (command.equals("echo")) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i < parsedTokens.size(); i++) {
                    sb.append(parsedTokens.get(i));
                    if (i < parsedTokens.size() - 1) {
                        sb.append(" ");
                    }
                }
                System.out.println(sb.toString());
            }

            else if (command.equals("cd")) {
                String targetPath = parsedTokens.size() > 1 ? parsedTokens.get(1) : "~";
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
                    System.out.println("cd: " + targetPath + ": No such file or directory");
                }
            }

            else if (command.equals("type")) {
                if (parsedTokens.size() < 2) {
                    System.out.println("type: missing operand");
                    continue;
                }
                String commandToCheck = parsedTokens.get(1);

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
                    ProcessBuilder pb = new ProcessBuilder(parsedTokens);

                    pb.directory(new File(currentDirectory));
                    pb.inheritIO();

                    Process process = pb.start();
                    process.waitFor();
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }

        scanner.close();
    }
}