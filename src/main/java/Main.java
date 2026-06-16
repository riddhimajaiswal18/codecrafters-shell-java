import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            if (input.equals("exit")) {
                break;
            } 
            else if (input.startsWith("echo ")) {
                String message = input.substring(5);
                System.out.println(message);
            } 
            // 1. Add the pwd command handling
            else if (input.equals("pwd")) {
                String currentDirectory = System.getProperty("user.dir");
                System.out.println(currentDirectory);
            }
            else if (input.startsWith("type ")) {
                String commandToCheck = input.substring(5).trim();

                // 2. Remember to update the type builtin so it recognizes pwd!
                if (commandToCheck.equals("exit") || commandToCheck.equals("echo") || 
                    commandToCheck.equals("type") || commandToCheck.equals("pwd")) {
                    System.out.println(commandToCheck + " is a shell builtin");
                } else {
                    String executablePath = getExecutablePath(commandToCheck);
                    if (executablePath != null) {
                        System.out.println(commandToCheck + " is " + executablePath);
                    } else {
                        System.out.println(commandToCheck + ": not found");
                    }
                }
            } 
            else {
                String[] inputParts = input.split(" ");
                String command = inputParts[0];
                
                String executablePath = getExecutablePath(command);

                if (executablePath != null) {
                    List<String> commandWithArgs = new ArrayList<>();
                    commandWithArgs.add(command); 
                    commandWithArgs.addAll(Arrays.asList(inputParts).subList(1, inputParts.length));

                    try {
                        ProcessBuilder pb = new ProcessBuilder(commandWithArgs);
                        pb.inheritIO(); 
                        Process process = pb.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.out.println(command + ": command not found");
                    }
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }
    }

    private static String getExecutablePath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) return null;

        String[] directories = pathEnv.split(File.pathSeparator);
        for (String directory : directories) {
            File file = new File(directory, command);
            if (file.exists() && file.canExecute()) {
                return file.getAbsolutePath();
            }
        }
        return null;
    }
}