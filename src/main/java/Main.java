import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            String input = scanner.nextLine();

            // Check if the user wants to exit the shell
            if (input.equals("exit")) {
                break; // This exits the while loop and terminates the program
            }

            // If it's not "exit", treat it as an invalid command
            System.out.println(input + ": command not found");
        }
    }
}