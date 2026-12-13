import javax.tools.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import java.util.stream.Stream;

/** Offline build and test launcher. Run from the project folder with Java 17 or newer. */
public class Build {
    private static final Path ROOT = Path.of("").toAbsolutePath();
    private static final Path DRIVER = ROOT.resolve("lib/h2-2.2.224.jar");
    private static final Path BUILD = ROOT.resolve("build");
    private static final String MAIN = "edu.kilometre.App";

    public static void main(String[] args) throws Exception {
        if (!Files.isRegularFile(DRIVER))
            throw new IOException("Extract the whole ZIP. The bundled H2 driver is missing.");
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null)
            throw new IllegalStateException("A full JDK 17+ is required to build or test.");
        Files.createDirectories(BUILD);
        Path classes = Files.createTempDirectory(BUILD, "compile-");
        try {
            compile(compiler, "src/main/java", classes, DRIVER.toString());
            Files.copy(ROOT.resolve("src/main/resources/schema.sql"), classes.resolve("schema.sql"));
            Path jar = ROOT.resolve("Kilometre.jar");
            writeJar(classes, jar);
            System.out.println("Built " + jar.getFileName() + " for Java 17+.");
            if (Arrays.asList(args).contains("test")) {
                String path = classes + File.pathSeparator + DRIVER;
                compile(compiler, "src/test/java", classes, path);
                String binary = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "java.exe"
                        : "java";
                Path java = Path.of(System.getProperty("java.home"), "bin", binary);
                int result = new ProcessBuilder(java.toString(), "-ea", "-Djava.awt.headless=true", "-cp", path,
                        "edu.kilometre.AcceptanceTest").inheritIO().start().waitFor();
                if (result != 0)
                    throw new IllegalStateException("Acceptance tests failed.");
            }
        } finally {
            try (Stream<Path> generated = Files.walk(classes)) {
                for (Path file : generated.sorted(Comparator.reverseOrder()).toList())
                    Files.deleteIfExists(file);
            }
        }
    }

    private static void compile(JavaCompiler compiler, String source, Path dest, String classpath)
            throws IOException {
        List<String> args = new ArrayList<>(
                List.of("--release", "17", "-encoding", "UTF-8", "-classpath", classpath, "-d", dest.toString()));
        try (Stream<Path> files = Files.walk(ROOT.resolve(source))) {
            files.filter(f -> f.toString().endsWith(".java")).sorted().forEach(f -> args.add(f.toString()));
        }
        if (compiler.run(null, System.out, System.err, args.toArray(String[]::new)) != 0)
            throw new IOException("Compilation failed.");
    }

    private static void writeJar(Path classes, Path target) throws IOException {
        Manifest manifest = new Manifest();
        Attributes main = manifest.getMainAttributes();
        main.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        main.put(Attributes.Name.MAIN_CLASS, MAIN);
        main.put(Attributes.Name.CLASS_PATH, "lib/" + DRIVER.getFileName());
        Path temporary = Files.createTempFile(BUILD, "kilometre-", ".jar");
        try {
            try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(temporary), manifest);
                    Stream<Path> files = Files.walk(classes)) {
                for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                    String name = classes.relativize(file).toString().replace(File.separatorChar, '/');
                    jar.putNextEntry(new JarEntry(name));
                    Files.copy(file, jar);
                    jar.closeEntry();
                }
            }
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}

