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

            else if (input.equals("pwd")) {
                System.out.println(currentDirectory);
            }

            else if (input.startsWith("echo ")) {
                System.out.println(input.substring(5));
            }

            // Updated cd logic to support Home directory (~)
            else if (input.startsWith("cd ")) {
                String targetPath = input.substring(3).trim();
                Path newPath;

                // 1. Check if the user is using the tilde (~) home shortcut
                if (targetPath.equals("~")) {
                    targetPath = System.getenv("HOME");
                    newPath = Paths.get(targetPath);
                } else if (targetPath.startsWith("~/")) {
                    String homeDir = System.getenv("HOME");
                    // Replace the leading "~/" with the actual home directory path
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

            else if (input.startsWith("type ")) {
                String command = input.substring(5).trim();

                if (command.equals("echo")
                        || command.equals("exit")
                        || command.equals("type")
                        || command.equals("pwd")
                        || command.equals("cd")) {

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
                    ProcessBuilder pb = new ProcessBuilder(Arrays.asList(parts));

                    pb.directory(new File(currentDirectory));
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