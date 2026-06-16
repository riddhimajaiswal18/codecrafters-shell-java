import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        // This loop will run indefinitely (the "Loop" part of REPL)
        while (true) {
            // 1. Read: Display the prompt and wait for input
            System.out.print("$ ");
            String input = scanner.nextLine();

            // 2. Eval & Print: For now, we treat everything as an invalid command
            System.out.println(input + ": command not found");
        }
    }
}