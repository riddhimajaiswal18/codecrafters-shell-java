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
            // 1. Check if the input starts with the "type " command
            else if (input.startsWith("type ")) {
                // Extract the argument after "type " (which is 5 characters long)
                String commandToCheck = input.substring(5).trim();

                // 2. Check if the argument matches any of our known shell builtins
                if (commandToCheck.equals("exit") || commandToCheck.equals("echo") || commandToCheck.equals("type")) {
                    System.out.println(commandToCheck + " is a shell builtin");
                } else {
                    System.out.println(commandToCheck + ": not found");
                }
            } 
            else {
                System.out.println(input + ": command not found");
            }
        }
    }
}