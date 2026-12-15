import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** Verifica a SINTAXE de todos os .java das pastas dadas (sem Minecraft/Forge). Uso: java tools/SyntaxCheck.java <pasta>... */
public class SyntaxCheck {
    public static void main(String[] args) throws Exception {
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        int files = 0, errors = 0;
        for (String a : args) {
            List<Path> src;
            try (Stream<Path> w = Files.walk(Paths.get(a))) { src = w.filter(p -> p.toString().endsWith(".java")).sorted().collect(Collectors.toList()); }
            StandardJavaFileManager fm = jc.getStandardFileManager(null, null, null);
            DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
            JavacTask t = (JavacTask) jc.getTask(null, fm, dc, List.of("-source", "17", "-proc:none", "-Xlint:-options"), null, fm.getJavaFileObjectsFromPaths(src));
            t.parse();
            for (Diagnostic<? extends JavaFileObject> d : dc.getDiagnostics()) {
                if (d.getKind() == Diagnostic.Kind.ERROR) { errors++; System.out.println("ERRO " + d.getSource().getName() + ":" + d.getLineNumber() + " " + d.getMessage(null)); }
            }
            files += src.size();
        }
        System.out.println("Arquivos analisados: " + files + " | erros de sintaxe: " + errors);
        if (errors > 0) System.exit(1);
    }
}
