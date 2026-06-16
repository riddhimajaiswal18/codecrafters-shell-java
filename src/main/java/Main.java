import java.io.File;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine();

            if (input.equals("exit")) {
                break;
            } 
            else if (input.startsWith("echo ")) {
                String message = input.substring(5);
                System.out.println(message);
            } 
            else if (input.startsWith("type ")) {
                String commandToCheck = input.substring(5).trim();

                // 1. Check if it's a built-in command
                if (commandToCheck.equals("exit") || commandToCheck.equals("echo") || commandToCheck.equals("type")) {
                    System.out.println(commandToCheck + " is a shell builtin");
                } else {
                    // 2. Search for the command in the PATH environment variable
                    String pathEnv = System.getenv("PATH");
                    boolean found = false;

                    if (pathEnv != null) {
                        // Split the PATH string using the OS-specific path separator (':' on Linux/Mac, ';' on Windows)
                        String[] directories = pathEnv.split(File.pathSeparator);

                        for (String directory : directories) {
                            File file = new File(directory, commandToCheck);
                            
                            // Check if the file exists and is an executable program
                            if (file.exists() && file.canExecute()) {
                                System.out.println(commandToCheck + " is " + file.getAbsolutePath());
                                found = true;
                                break; // Stop searching once we find the first match
                            }
                        }
                    }

                    // 3. If it's not a builtin and not in the PATH, it's not found
                    if (!found) {
                        System.out.println(commandToCheck + ": not found");
                    }
                }
            } 
            else {
                System.out.println(input + ": command not found");
            }
        }
    }
}