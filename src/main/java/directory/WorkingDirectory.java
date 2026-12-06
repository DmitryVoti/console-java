package directory;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

import static java.util.Comparator.comparing;
import static java.util.Optional.ofNullable;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

/**
 * Класс, реализующий управление рабочим каталогом в соответствии с паттерном проектирования «Одиночка» (Singleton).
 * Обеспечивает навигацию по файловой системе, просмотр содержимого, создание и удаление директорий,
 * а также поиск файлов и построение дерева каталогов.
 */
@Getter
@Slf4j
public class WorkingDirectory {
    @Nullable
    private static WorkingDirectory instance;

    @NonNull
    private String directoryName;

    /**
     * Приватный конструктор для реализации шаблона Singleton.
     * Инициализирует рабочий каталог по заданному пути, приводя его к каноническому виду.
     *
     * @param directoryName путь к каталогу
     * @throws IOException если путь некорректен
     */
    private WorkingDirectory(@NonNull final String directoryName) throws IOException {
        this.directoryName = new File(directoryName).getCanonicalPath();
        log.debug("Инициализирован рабочий каталог Singleton: {}", this.directoryName);
    }

    /**
     * Возвращает единственный экземпляр класса {@link WorkingDirectory}.
     * Если экземпляр еще не создан, проверяет существование и тип переданного пути.
     *
     * @param directoryName путь к рабочему каталогу
     * @return единственный экземпляр {@link WorkingDirectory}
     * @throws IOException если каталог не существует или путь не является директорией
     */
    public static WorkingDirectory getInstance(@NonNull final String directoryName) throws IOException {
        log.debug("Запрос экземпляра Singleton для каталога: {}", directoryName);
        val dir = new File(directoryName);
        if (!dir.exists()) {
            val errorMsg = "Каталога не существует: " + directoryName;
            log.error("Внештатная ситуация при getInstance: {}", errorMsg);
            throw new IOException(errorMsg);
        }
        if (!dir.isDirectory()) {
            val errorMsg = "Путь не является каталогом: " + directoryName;
            log.error("Внештатная ситуация при getInstance: {}", errorMsg);
            throw new IOException(errorMsg);
        }
        if (instance == null) {
            instance = new WorkingDirectory(directoryName);
            return instance;
        }
        instance.directoryName = dir.getCanonicalPath();
        log.debug("Экземпляр Singleton обновлен на каталог: {}", instance.directoryName);
        return instance;
    }

    /**
     * Выводит в стандартный поток вывода приглашение командной строки с текущим путем (например, `C:\Path>`).
     *
     * @throws IOException если не удалось получить канонический путь
     */
    public void printCurrentDirectory() throws IOException {
        System.out.print(new File(directoryName).getCanonicalPath() + ">");
    }

    /**
     * Выводит содержимое текущего рабочего каталога с учетом флагов фильтрации и глубины.
     *
     * @param directoriesOnly если true, выводить только директории
     * @param firstLevelOnly  если true, выполнять поиск только на первом уровне вложений
     * @return объект {@link OperationResult} со статусом выполнения операции
     */
    public OperationResult print(final boolean directoriesOnly, final boolean firstLevelOnly) {
        try {
            log.debug(
                "Вывод содержимого каталога {} (directoriesOnly={}, firstLevelOnly={})",
                directoryName,
                directoriesOnly,
                firstLevelOnly
            );
            val dir = new File(directoryName);
            if (!FileUtils.isDirectory(dir)) {
                val errorMsg = "Путь не существует или не является каталогом: " + directoryName;
                log.error("Внештатная ситуация: {}", errorMsg);
                return OperationResult.builder()
                    .status(OperationResult.Status.ERROR)
                    .message(errorMsg)
                    .build();
            }
            printRecursive(dir, "", directoriesOnly, firstLevelOnly);
            val msg = "Выведено содержимое каталога: " + directoryName;
            log.info("Штатная ситуация: {}", msg);
            return OperationResult.builder()
                .status(OperationResult.Status.OK)
                .message(msg)
                .build();
        } catch (Exception thrown) {
            val errorMsg = "Ошибка при выводе содержимого: " + thrown.getMessage();
            log.error("Внештатная ситуация: {}", errorMsg, thrown);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
    }

    /**
     * Отрисовывает иерархическое дерево файлов и папок.
     * Если передан путь, сохраняет структуру в файл `directory_structure.txt` по указанному пути,
     * иначе выводит результат в консоль.
     *
     * @param path директория для сохранения файла структуры (может быть null)
     * @return объект {@link OperationResult} со статусом выполнения операции
     */
    public OperationResult drawFileTree(@Nullable final String path) {
        try {
            log.debug("Отрисовка дерева каталогов для {} (outputPath={})", directoryName, path);
            val dir = new File(directoryName);
            if (!FileUtils.isDirectory(dir)) {
                val errorMsg = "Невозможно отрисовать дерево, путь " + directoryName + " не существует или не является каталогом";
                log.error("Внештатная ситуация: {}", errorMsg);
                return OperationResult.builder()
                    .status(OperationResult.Status.ERROR)
                    .message(errorMsg)
                    .build();
            }
            if (isNotBlank(path)) {
                return writeTreeToFile(dir, path);
            }
            System.out.println(dir.getName());
            drawFileTreeRecursive(dir, "", System.out);
            val msg = "Дерево каталогов успешно отрисовано для: " + directoryName;
            log.info("Штатная ситуация: {}", msg);
            return OperationResult.builder()
                .status(OperationResult.Status.OK)
                .message(msg)
                .build();
        } catch (Exception thrown) {
            val errorMsg = "Не удалось отрисовать дерево: " + thrown.getMessage();
            log.error("Внештатная ситуация: {}", errorMsg, thrown);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
    }

    /**
     * Выводит в консоль абсолютный путь родительского каталога текущей рабочей директории.
     *
     * @return объект {@link OperationResult} со статусом выполнения
     */
    public OperationResult printParentPath() {
        log.debug("Запрос родительского каталога для: {}", directoryName);
        val parent = new File(directoryName).getParentFile();
        if (parent == null) {
            val errorMsg = "Родительский каталог отсутствует (текущий каталог — корень)";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        System.out.println(parent.getAbsolutePath());
        val msg = "Родительский каталог: " + parent.getAbsolutePath();
        log.info("Штатная ситуация: {}", msg);
        return OperationResult.builder()
            .status(OperationResult.Status.OK)
            .message(msg)
            .build();
    }

    /**
     * Выполняет переход к родительскому каталогу, изменяя значение рабочего каталога.
     *
     * @return объект {@link OperationResult} со статусом выполнения
     */
    public OperationResult toParentDirectory() {
        log.debug("Переход в родительский каталог из: {}", directoryName);
        val parent = new File(directoryName).getParentFile();
        if (parent == null) {
            val errorMsg = "Невозможно перейти к родителю — родительский каталог отсутствует";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        this.directoryName = parent.getAbsolutePath();
        val msg = "Выполнен переход в родительский каталог: " + directoryName;
        log.info("Штатная ситуация: {}", msg);
        return OperationResult.builder()
            .status(OperationResult.Status.OK)
            .message(msg)
            .build();
    }

    /**
     * Проверяет, существует ли дочерний каталог с заданным именем в текущем рабочем каталоге.
     *
     * @param targetName имя проверяемого каталога
     * @return объект {@link OperationResult} со статусом выполнения
     */
    public OperationResult isItChildDirectory(@Nullable final String targetName) {
        log.debug("Проверка наличия дочернего каталога '{}' в {}", targetName, directoryName);
        if (isBlank(targetName)) {
            val errorMsg = "Имя искомой директории не может быть пустым";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        val dir = new File(directoryName);
        if (!dir.isDirectory()) {
            System.out.println("false");
            val errorMsg = "Текущий путь не является каталогом: " + directoryName;
            log.error("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        val files = dir.listFiles();
        if (files != null && Arrays.stream(files)
            .anyMatch(file -> file.getName().equals(targetName) && file.isDirectory())) {
            System.out.println("true");
            val msg = "Подкаталог '" + targetName + "' существует в текущем каталоге";
            log.info("Штатная ситуация: {}", msg);
            return OperationResult.builder()
                .status(OperationResult.Status.OK)
                .message(msg)
                .build();
        }
        System.out.println("false");
        val errorMsg = "Дочерняя папка '" + targetName + "' не найдена";
        log.warn("Внештатная ситуация: {}", errorMsg);
        return OperationResult.builder()
            .status(OperationResult.Status.ERROR)
            .message(errorMsg)
            .build();
    }

    /**
     * Выполняет переход в подкаталог по его имени или возврат к родителю при передаче "..".
     *
     * @param name имя подкаталога или ".."
     * @return объект {@link OperationResult} со статусом выполнения
     */
    public OperationResult toSubdirectory(@Nullable final String name) {
        log.debug("Переход в подкаталог '{}' из {}", name, directoryName);
        val dir = new File(directoryName);
        if (!FileUtils.isDirectory(dir)) {
            val errorMsg = "Родительский каталог не существует или не является каталогом: " + directoryName;
            log.error("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        if (isBlank(name)) {
            val errorMsg = "Имя подкаталога не может быть пустым";
            log.error("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        if ("..".equals(name)) {
            return toParentDirectory();
        }
        val subFolder = new File(dir, name);
        if (!FileUtils.isDirectory(subFolder)) {
            val errorMsg = "Невозможно перейти в подкаталог, каталога не существует: '" + name + "'";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        try {
            this.directoryName = subFolder.getCanonicalPath();
            val msg = "Успешный переход в подкаталог: " + name;
            log.info("Штатная ситуация: {}", msg);
            return OperationResult.builder()
                .status(OperationResult.Status.OK)
                .message(msg)
                .build();
        } catch (IOException thrown) {
            val errorMsg = "Ошибка при вычислении canonical path для " + name;
            log.error("Внештатная ситуация: {}", errorMsg, thrown);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
    }

    /**
     * Создает новый каталог с указанным именем внутри текущего рабочего каталога.
     *
     * @param name имя создаваемой папки
     * @return объект {@link OperationResult} со статусом выполнения
     */
    public OperationResult createNewDirectory(@Nullable final String name) {
        log.debug("Создание каталога '{}' в {}", name, directoryName);
        if (isBlank(name)) {
            val errorMsg = "Имя подкаталога не может быть пустым";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        val dir = new File(directoryName);
        if (!FileUtils.isDirectory(dir)) {
            val errorMsg = "Невозможно создать подкаталог, родительский каталог не существует или не является каталогом: " + directoryName;
            log.error("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        val subFolder = new File(dir, name);
        if (subFolder.exists()) {
            val errorMsg = "Подкаталог '" + name + "' уже существует";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        if (!subFolder.mkdir()) {
            val errorMsg = "Не удалось создать подкаталог: " + name;
            log.error("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        val successMsg = "Подкаталог успешно создан: " + subFolder.getAbsolutePath();
        System.out.println("Подкаталог успешно создан: " + subFolder.getName());
        log.info("Штатная ситуация: {}", successMsg);
        return OperationResult.builder()
            .status(OperationResult.Status.OK)
            .message(successMsg)
            .build();
    }

    /**
     * Выполняет поиск файлов или папок по маске/имени в текущем каталоге и всех подкаталогах.
     *
     * @param filename        имя файла или расширение для поиска
     * @param onlyDirectories если true, искать только директории
     * @return объект {@link OperationResult} со статусом выполнения
     */
    public OperationResult findFile(@Nullable final String filename, final boolean onlyDirectories) {
        log.debug("Поиск '{}' в {} (onlyDirectories={})", filename, directoryName, onlyDirectories);
        if (isBlank(filename)) {
            val errorMsg = "Имя искомого файла или каталога не может быть пустым";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        try (val stream = Files.walk(Paths.get(directoryName))) {
            stream.filter(onlyDirectories ? Files::isDirectory : Files::isRegularFile)
                .map(Path::toAbsolutePath)
                .filter(candidatePath -> matchesSearch(candidatePath, filename, onlyDirectories))
                .map(Path::toString)
                .forEach(System.out::println);
            val msg = "Поиск '" + filename + "' успешно выполнен";
            log.info("Штатная ситуация: {}", msg);
            return OperationResult.builder()
                .status(OperationResult.Status.OK)
                .message(msg)
                .build();
        } catch (IOException thrown) {
            val errorMsg = "Ошибка при поиске файла '" + filename + "': " + thrown.getMessage();
            log.error("Внештатная ситуация: {}", errorMsg, thrown);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
    }

    /**
     * Удаляет файл или подкаталог в рабочем каталоге.
     * При необходимости поддерживает рекурсивное удаление содержимого подкаталогов.
     *
     * @param filename              имя удаляемого файла или каталога
     * @param includeSubdirectories если true, удалять каталог вместе со всем содержимым
     * @return объект {@link OperationResult} со статусом выполнения
     */
    public OperationResult truncate(@Nullable final String filename, final boolean includeSubdirectories) {
        log.debug("Удаление '{}' из {} (includeSubdirectories={})", filename, directoryName, includeSubdirectories);
        if (isBlank(filename)) {
            val errorMsg = "Имя файла или каталога для удаления не может быть пустым";
            log.warn("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        try {
            val file = new File(directoryName, filename);
            if (!file.exists()) {
                val errorMsg = "Не удалось удалить, " + filename + " не существует.";
                log.warn("Внештатная ситуация: {}", errorMsg);
                return OperationResult.builder()
                    .status(OperationResult.Status.ERROR)
                    .message(errorMsg)
                    .build();
            }
            val deletedContents = !includeSubdirectories || deleteSubtree(file);
            if (!(deletedContents && file.delete())) {
                val errorMsg = "Не удалось полностью удалить: " + filename;
                log.warn("Внештатная ситуация: {}", errorMsg);
                return OperationResult.builder()
                    .status(OperationResult.Status.ERROR)
                    .message(errorMsg)
                    .build();
            }
            val msg = "Успешно удалено: " + filename;
            log.info("Штатная ситуация: {}", msg);
            return OperationResult.builder()
                .status(OperationResult.Status.OK)
                .message(msg)
                .build();
        } catch (Exception thrown) {
            val errorMsg = "Ошибка при выполнении операции truncate: " + thrown.getMessage();
            log.error("Внештатная ситуация: {}", errorMsg, thrown);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
    }

    /**
     * Рекурсивный вспомогательный метод для обхода и вывода содержимого каталога.
     *
     * @param dir             текущий файл или директория
     * @param prefix          текстовый префикс для визуального оформления дерева
     * @param directoriesOnly флаг вывода только директорий
     * @param firstLevelOnly  флаг ограничения глубины первым уровнем
     * @throws IOException если путь не существует или не удалось прочитать каталог
     */
    private void printRecursive(
        @NonNull final File dir,
        @NonNull final String prefix,
        final boolean directoriesOnly,
        final boolean firstLevelOnly
    ) throws IOException {

        if (!dir.exists()) {
            throw new IOException("Путь не существует: " + dir.getAbsolutePath());
        }
        if (!(directoriesOnly && dir.isFile())) {
            System.out.println(prefix + dir.getName());
        }
        if (!dir.isDirectory()) {
            return;
        }
        ofNullable(dir.listFiles())
            .map(Arrays::stream)
            .orElseThrow(() -> new IOException("Не удалось прочитать содержимое каталога: " + dir.getAbsolutePath()))
            .sorted(comparing(File::getName))
            .toList()
            .forEach(currentFile -> printEntry(currentFile, prefix, directoriesOnly, firstLevelOnly));
    }

    private void printEntry(
        @NonNull final File currentFile,
        @NonNull final String prefix,
        final boolean directoriesOnly,
        final boolean firstLevelOnly
    ) {

        if (firstLevelOnly) {
            if (!directoriesOnly || currentFile.isDirectory()) {
                System.out.println(prefix + "│  " + currentFile.getName());
            }
            return;
        }
        if (Files.isSymbolicLink(currentFile.toPath())) {
            if (!directoriesOnly || currentFile.isDirectory()) {
                System.out.println(prefix + "│  " + currentFile.getName() + " [symlink]");
            }
            return;
        }
        try {
            printRecursive(currentFile, prefix + "│  ", directoriesOnly, false);
        } catch (IOException thrown) {
            log.error("Ошибка при обходе вложенного каталога: {}", currentFile.getAbsolutePath(), thrown);
        }
    }

    private OperationResult writeTreeToFile(@NonNull final File dir, @NonNull final String path) {
        log.debug("Сохранение дерева каталогов {} в файл по пути {}", dir.getAbsolutePath(), path);
        val outputFile = new File(path, "directory_structure.txt");
        val parentDir = outputFile.getParentFile();
        if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
            val errorMsg = "Не удалось создать каталоги для файла вывода: " + parentDir.getAbsolutePath();
            log.error("Внештатная ситуация: {}", errorMsg);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        try (val fileOut = new PrintStream(
            new FileOutputStream(outputFile),
            true,
            StandardCharsets.UTF_8)
        ) {

            fileOut.println(dir.getName());
            drawFileTreeRecursive(dir, "", fileOut);
            if (fileOut.checkError()) {
                val errorMsg = "Ошибка записи при сохранении дерева в файл: " + outputFile.getAbsolutePath();
                log.error("Внештатная ситуация: {}", errorMsg);
                return OperationResult.builder()
                    .status(OperationResult.Status.ERROR)
                    .message(errorMsg)
                    .build();
            }
        } catch (IOException thrown) {
            val errorMsg = "Не удалось записать дерево в файл: " + thrown.getMessage();
            log.error("Внештатная ситуация: {}", errorMsg, thrown);
            return OperationResult.builder()
                .status(OperationResult.Status.ERROR)
                .message(errorMsg)
                .build();
        }
        val msg = "Дерево каталогов успешно сохранено в файл: " + outputFile.getAbsolutePath();
        log.info("Штатная ситуация: {}", msg);
        return OperationResult.builder()
            .status(OperationResult.Status.OK)
            .message(msg)
            .build();
    }

    /**
     * Рекурсивный вспомогательный метод для генерации текстового представления дерева файлов.
     *
     * @param dir    текущая директория
     * @param prefix текущий отступ для ветвления
     * @param ps     поток вывода (в файл или консоль)
     */
    private void drawFileTreeRecursive(
        @NonNull final File dir,
        @NonNull final String prefix,
        @NonNull final PrintStream ps
    ) {

        if (!dir.isDirectory() || Files.isSymbolicLink(dir.toPath())) {
            return;
        }
        val listFiles = dir.listFiles();
        if (listFiles == null || listFiles.length == 0) {
            return;
        }
        val sortedFiles = Arrays.stream(listFiles)
            .sorted(comparing(File::getName))
            .toList();
        for (int index = 0; index < sortedFiles.size() - 1; index++) {
            val currentFile = sortedFiles.get(index);
            ps.println(prefix + "├── " + currentFile.getName());
            if (currentFile.isDirectory() && !Files.isSymbolicLink(currentFile.toPath())) {
                drawFileTreeRecursive(currentFile, prefix + "│   ", ps);
            }
        }
        val lastFile = sortedFiles.getLast();
        ps.println(prefix + "└── " + lastFile.getName());
        if (lastFile.isDirectory() && !Files.isSymbolicLink(lastFile.toPath())) {
            drawFileTreeRecursive(lastFile, prefix + "    ", ps);
        }
    }

    private boolean matchesSearch(
        @NonNull final Path candidatePath,
        @NonNull final String filename,
        final boolean onlyDirectories
    ) {

        val name = candidatePath.getFileName().toString().toLowerCase();
        val search = filename.toLowerCase();
        if (onlyDirectories) {
            return name.contains(search);
        }
        return search.startsWith(".")
            ? name.endsWith(search)
            : name.contains(search);
    }

    /**
     * Рекурсивный вспомогательный метод для очистки содержимого каталога перед удалением.
     *
     * @param dir каталог для очистки
     * @return true, если удаление прошло успешно
     */
    private boolean deleteSubtree(@NonNull final File dir) {
        log.debug("Очистка содержимого каталога: {}", dir.getAbsolutePath());
        return ofNullable(dir.listFiles())
            .map(files -> Arrays.stream(files)
                .map(this::deleteEntry)
                .reduce(true, (acc, item) -> acc && item))
            .orElse(false);
    }

    private boolean deleteEntry(@NonNull final File file) {
        if (Files.isSymbolicLink(file.toPath()) || !file.isDirectory()) {
            return file.delete();
        }
        return deleteSubtree(file) && file.delete();
    }
}