package cli;

import directory.OperationResult;
import directory.WorkingDirectory;
import jakarta.annotation.Nullable;
import java.io.File;
import java.util.Arrays;
import java.util.Scanner;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import lombok.val;

import static org.apache.commons.lang3.StringUtils.isNotBlank;

@Slf4j
public class ConsoleApplication {
    private static final String DEFAULT_DIRECTORY_NAME = "my_folder";

    public static void initiateStartDirectory() {
        val initialDir = new File(DEFAULT_DIRECTORY_NAME);
        if (!initialDir.exists()) {
            log.debug("Стартовый каталог не найден, пробуем создать: {}", initialDir.getAbsolutePath());
            if (initialDir.mkdir()) {
                log.info("Создан стартовый каталог: {}", initialDir.getAbsolutePath());
            } else {
                log.error("Не удалось создать стартовый каталог: {}", initialDir.getAbsolutePath());
            }
        }
    }

    public static void run() {
        log.info("Запуск консольного приложения 'WorkingDirectory'");
        initiateStartDirectory();

        try (val scan = new Scanner(System.in)) {
            val workingDirectory = WorkingDirectory.getInstance(DEFAULT_DIRECTORY_NAME);
            runCommandLoop(scan, workingDirectory);
        } catch (Exception thrown) {
            System.out.println("Ошибка инициализации: " + thrown.getMessage());
            log.error("Критическая ошибка при инициализации WorkingDirectory", thrown);
        } finally {
            log.info("Программа завершила свою работу");
        }
    }

    private static void runCommandLoop(@NonNull final Scanner scan, @NonNull final WorkingDirectory workingDirectory) {
        var isRunning = true;
        while (isRunning) {
            try {
                workingDirectory.printCurrentDirectory();
                if (!scan.hasNextLine()) {
                    break;
                }

                val input = scan.nextLine().strip();
                if (!isNotBlank(input)) {
                    continue;
                }

                log.debug("Получена строка ввода: '{}'", input);
                isRunning = processCommand(workingDirectory, input.split("\\s+"));
            } catch (Exception thrown) {
                System.out.println("Ошибка: " + thrown.getMessage());
                log.error("Внештатная ситуация: исключение во время выполнения команды", thrown);
            }
        }
    }

    private static boolean processCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        if (words.length == 0) {
            return true;
        }

        val command = words[0];
        log.debug("Обработка команды: '{}'", command);
        if ("exit".equals(command)) {
            log.info("Штатная ситуация: завершение работы программы пользователем");
            return false;
        }

        executeCommand(workingDirectory, command, words);
        return true;
    }

    private static void executeCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String command,
        @NonNull final String[] words
    ) {

        switch (command) {
            case "cd" -> handleCdCommand(workingDirectory, words);
            case "istChildSbd" -> handleIsChildCommand(workingDirectory, words);
            case "parPath" -> handleStatus(workingDirectory.printParentPath());
            case "dir" -> handleDirCommand(workingDirectory, words);
            case "tree" -> handleTreeCommand(workingDirectory, words);
            case "mkdir" -> handleMkdirCommand(workingDirectory, words);
            case "find" -> handleFindCommand(workingDirectory, words);
            case "truncate" -> handleTruncateCommand(workingDirectory, words);
            case "help" -> {
                printHelp();
                log.info("Штатная ситуация: выведена справка по командам");
            }
            default -> {
                System.out.println("Неизвестная команда. Введите 'help' для справки.");
                log.warn("Внештатная ситуация: введена неизвестная команда -> '{}'", command);
            }
        }
    }

    private static void handleCdCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        if (hasInsufficientArgs("cd", words, 2)) {
            return;
        }
        handleStatus(workingDirectory.toSubdirectory(words[words.length - 1]));
    }

    private static void handleIsChildCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        if (hasInsufficientArgs("istChildSbd", words, 2)) {
            return;
        }
        handleStatus(workingDirectory.isItChildDirectory(words[words.length - 1]));
    }

    private static void handleDirCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        val args = Arrays.asList(words);
        handleStatus(workingDirectory.print(args.contains("-d"), !args.contains("-all")));
    }

    private static void handleTreeCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        handleStatus(workingDirectory.drawFileTree(extractTargetPath(words)));
    }

    private static void handleMkdirCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        if (hasInsufficientArgs("mkdir", words, 2)) {
            return;
        }
        handleStatus(workingDirectory.createNewDirectory(words[words.length - 1]));
    }

    private static void handleFindCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        if (hasInsufficientArgs("find", words, 2)) {
            return;
        }
        val onlyDirectories = Arrays.asList(words).contains("-d");
        if (onlyDirectories && hasInsufficientArgs("find", words, 3)) {
            return;
        }
        handleStatus(workingDirectory.findFile(words[words.length - 1], onlyDirectories));
    }

    private static void handleTruncateCommand(
        @NonNull final WorkingDirectory workingDirectory,
        @NonNull final String[] words
    ) {

        if (hasInsufficientArgs("truncate", words, 2)) {
            return;
        }
        val recursive = Arrays.asList(words).contains("-d");
        if (recursive && hasInsufficientArgs("truncate", words, 3)) {
            return;
        }
        handleStatus(workingDirectory.truncate(words[words.length - 1], recursive));
    }

    private static boolean hasInsufficientArgs(
        @Nullable final String commandName,
        @NonNull final String[] words,
        final int minLength
    ) {
        if (words.length >= minLength) {
            return false;
        }

        System.out.println("Недостаточно аргументов");

        if (isNotBlank(commandName)) {
            log.warn("Внештатная ситуация: команда '{}' вызвана с недостаточным количеством аргументов", commandName);
        }
        return true;
    }

    @Nullable
    private static String extractTargetPath(@NonNull final String[] words) {
        for (var index = 1; index < words.length; index++) {
            if ("-o".equals(words[index]) && index + 1 < words.length) {
                return words[index + 1];
            }
        }
        return null;
    }

    private static void handleStatus(@NonNull final OperationResult status) {
        if (status.status() == OperationResult.Status.OK) {
            log.info("Штатная ситуация: {}", status.message());
            return;
        }
        System.out.println("Ошибка: " + status.message());
        log.warn("Внештатная ситуация: {}", status.message());
    }

    private static void printHelp() {
        System.out.println("""
            Доступные команды:
              cd <имя_папки>              - перейти в подпапку (или '..' для перехода в родительскую)
              parPath                     - вывести абсолютный путь родительской папки
              istChildSbd <имя_папки>     - проверить, является ли папка дочерней (выводит true/false)
              dir [-d] [-all]             - вывести содержимое текущего каталога
                [-d]       показывать только директории
                [-all]     включать содержимое всех вложенных папок
              tree [путь | -o <каталог>] - построить дерево (в консоль или в directory_structure.txt)
                [путь | -o <каталог>] каталог, куда сохранить directory_structure.txt
              mkdir <имя>                 - создать новую папку
              find <имя_или_расширение> [-d] - найти файл или папку (подстрока или '.ext')
                [-d]       искать только директории
              truncate [-d] <имя>         - удалить файл или папку
                [-d]       удалить вложенные директории рекурсивно
              help                        - показать эту справку
              exit                        - выйти из программы""");
    }
}