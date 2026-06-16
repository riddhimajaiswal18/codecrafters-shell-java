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
            // 1. Check if the input starts with the echo command
            else if (input.startsWith("echo ")) {
                // 2. Extract everything after "echo " (which is 5 characters long)
                String message = input.substring(5);
                System.out.println(message);
            } 
            // 3. Fallback to command not found
            else {
                System.out.println(input + ": command not found");
            }
        }
    }
}