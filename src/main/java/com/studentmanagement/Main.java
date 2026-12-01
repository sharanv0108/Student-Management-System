package com.studentmanagement;

import com.studentmanagement.ui.ConsoleMenu;
import com.studentmanagement.util.CsvFileManager;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {

        if (args.length > 1) {

            System.err.println(
                    "Usage: java -jar student-management-system.jar [data-file]"
            );

            System.exit(1);
        }

        Path dataPath = args.length == 1
                ? Path.of(args[0])
                : Path.of("data", "academic-records.csv");

        CsvFileManager fileManager =
                new CsvFileManager(dataPath);

        try {

            CsvFileManager.Data data = fileManager.load();

            try (Scanner scanner = new Scanner(System.in)) {

                ConsoleMenu menu = new ConsoleMenu(
                        scanner,
                        fileManager,
                        data
                );

                if (!menu.run()) {
                    System.exit(1);
                }
            }

        } catch (IOException e) {

            System.err.println(
                    "Unable to load academic records: "
                            + e.getMessage()
            );

            System.err.println(
                    "The existing data file has not been overwritten."
            );

            System.exit(1);
        }
    }
}
