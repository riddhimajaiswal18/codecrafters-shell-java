import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        // 1. Display the prompt (Keep this from the previous stage)
        System.out.print("$ ");

        // 2. Read the user's input
        Scanner sc = new Scanner(System.in);
        String input = sc.nextLine();

        // 3. Print the "command not found" error message
        System.out.println(input + ": command not found");
    }
}