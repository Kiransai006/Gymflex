import com.sun.source.util.JavacTask;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

/** Parses (does not type-check) every Java file: catches syntax errors without any dependencies. */
public class SyntaxCheck {
    public static void main(String[] args) throws Exception {
        List<File> files;
        try (var walk = Files.walk(Path.of(args[0]))) {
            files = walk.filter(p -> p.toString().endsWith(".java")).map(Path::toFile).toList();
        }
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var compiler = ToolProvider.getSystemJavaCompiler();
        try (var fm = compiler.getStandardFileManager(diagnostics, null, null)) {
            var task = (JavacTask) compiler.getTask(null, fm, diagnostics, null, null,
                    fm.getJavaFileObjectsFromFiles(files));
            task.parse();
        }
        long errors = diagnostics.getDiagnostics().stream().filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .peek(System.out::println).count();
        System.out.println(files.size() + " Java files parsed, " + errors + " syntax errors");
        System.exit(errors == 0 ? 0 : 1);
    }
}
