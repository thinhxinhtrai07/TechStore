import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

/** Portable JDK-only build, including project paths containing spaces or Vietnamese. */
class Build {
    public static void main(String[] args) throws Exception {
        Path root = Path.of("").toAbsolutePath();
        Path main = root.resolve("target/classes");
        compile(root.resolve("src/main/java"), main, null);
        Files.createDirectories(main.resolve("database"));
        Files.copy(root.resolve("database/TechStoreDB.sql"),main.resolve("database/TechStoreDB.sql"),StandardCopyOption.REPLACE_EXISTING);
        Path dist = root.resolve("dist");
        Files.createDirectories(dist);
        var manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "vn.techstore.Main");
        try (var jar = new JarOutputStream(Files.newOutputStream(dist.resolve("TechStore.jar")), manifest);
             var files = Files.walk(main)) {
            for (Path path : files.filter(Files::isRegularFile).sorted().toList()) {
                var entry = new JarEntry(main.relativize(path).toString().replace(File.separatorChar, '/'));
                entry.setTime(0);
                jar.putNextEntry(entry);
                Files.copy(path, jar);
                jar.closeEntry();
            }
        }
        System.out.println("Built dist/TechStore.jar");
        if (args.length > 0 && args[0].equals("test")) {
            Path tests = root.resolve("target/test-classes");
            compile(root.resolve("src/test/java"), tests, main.toString());
            String classpath = main + File.pathSeparator + tests + File.pathSeparator + root.resolve("lib/*");
            String executable = Path.of(System.getProperty("java.home"), "bin",
                    System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "java.exe" : "java").toString();
            int result = new ProcessBuilder(executable, "-cp", classpath, "vn.techstore.StoreTest")
                    .inheritIO().start().waitFor();
            if (result != 0) throw new IllegalStateException("Tests failed: " + result);
            int setup = new ProcessBuilder(executable,"-cp",classpath,"vn.techstore.data.SetupTest")
                    .inheritIO().start().waitFor();
            if (setup != 0) throw new IllegalStateException("SQL setup tests failed: " + setup);
        }
    }

    private static void compile(Path source, Path output, String classpath) throws IOException {
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("Build requires a complete JDK 17 or newer.");
        if (Files.exists(output)) {
            try (var files = Files.walk(output)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
        Files.createDirectories(output);
        var options = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", output.toString()));
        if (Files.isRegularFile(Path.of(System.getProperty("java.home"), "lib", "ct.sym"))) {
            options.addAll(List.of("--release", "17"));
        } else {
            options.addAll(List.of("-source", "17", "-target", "17", "-Xlint:-options"));
        }
        if (classpath != null) options.addAll(List.of("-cp", classpath));
        try (var files = Files.walk(source);
             var manager = compiler.getStandardFileManager(null, null, java.nio.charset.StandardCharsets.UTF_8)) {
            var sources = files.filter(p -> p.toString().endsWith(".java")).sorted().toList();
            boolean ok = compiler.getTask(null, manager, null, options, null,
                    manager.getJavaFileObjectsFromPaths(sources)).call();
            if (!ok) throw new IllegalStateException("Compilation failed.");
        }
    }
}
