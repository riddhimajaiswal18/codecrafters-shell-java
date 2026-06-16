import java.io.File;
import java.util.Arrays;
import java.util.Scanner;
public class Main {
    public static File findExecutable(String command) {
        String pathEnv = System.getenv("PATH");
        String[] paths = pathEnv.split(File.pathSeparator);
        for (String path : paths) {
            File file = new File(path, command);
            if (file.exists() && file.canExecute()) {
                return file;
            }
        }
        return null;
    }
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.print("$ ");

            String input = scanner.nextLine();

            if (input.equals("exit")) {
                break;
            }

            else if (input.equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
            }

            else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            }

            else if (input.startsWith("type ")) {

                String command = input.substring(5);

                if (command.equals("echo")
                        || command.equals("exit")
                        || command.equals("type")
                        || command.equals("pwd")) {

                    System.out.println(command + " is a shell builtin");

                } else {

                    File executable = findExecutable(command);

                    if (executable != null) {
                        System.out.println(command + " is " + executable.getAbsolutePath());
                    } else {
                        System.out.println(command + ": not found");
                    }
                }
            }

            else {

                String[] parts = input.split(" ");

                File executable = findExecutable(parts[0]);

                if (executable != null) {

                    ProcessBuilder pb =
                            new ProcessBuilder(Arrays.asList(parts));

                    pb.inheritIO();

                    Process process = pb.start();

                    process.waitFor();

                } else {

                    System.out.println(parts[0] + ": command not found");
                }
            }
        }

        scanner.close();
    }
}