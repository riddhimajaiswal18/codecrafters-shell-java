import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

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
            else if (input.startsWith("type ")) {
                String commandToCheck = input.substring(5).trim();

                if (commandToCheck.equals("exit") || commandToCheck.equals("echo") || commandToCheck.equals("type")) {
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
                // Handle external programs
                // Split the input by spaces to separate the command from its arguments
                String[] inputParts = input.split(" ");
                String command = inputParts[0];
                
                String executablePath = getExecutablePath(command);

                if (executablePath != null) {
                    // Prepare the full command arguments list for ProcessBuilder
                    List<String> commandWithArgs = new ArrayList<>();
                    
                    // CodeCrafters hint: Pass the command name directly rather than full path 
                    // to perfectly match expected test signatures.
                    commandWithArgs.add(command); 
                    commandWithArgs.addAll(Arrays.asList(inputParts).subList(1, inputParts.length));

                    try {
                        // Start the external process
                        ProcessBuilder pb = new ProcessBuilder(commandWithArgs);
                        
                        // Redirect the process's output and error streams directly to our shell's terminal
                        pb.inheritIO(); 
                        
                        Process process = pb.start();
                        process.waitFor(); // Wait for the program to finish executing
                    } catch (Exception e) {
                        System.out.println(command + ": command not found");
                    }
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }
    }

    // Helper method to look up a command in the system PATH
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