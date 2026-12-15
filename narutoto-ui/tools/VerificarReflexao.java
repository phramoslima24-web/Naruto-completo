import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.util.*;
import javax.lang.model.element.Modifier;

/** Uso: java tools/VerificarReflexao.java <pasta com as fontes das partes>. So analisa sintaxe: nao precisa do Forge. */
public class VerificarReflexao {
    // classe | membro | campo/metodo(parametros) | tipo | modificadores exigidos
    static final String SPEC = """
com.uchihaultimate.eyes.ClientEyeCache|get|(UUID)|EyeData|public static
com.uchihaultimate.core.EyeData|left||Eye|public
com.uchihaultimate.core.EyeData|right||Eye|public
com.uchihaultimate.core.EyeData|activeEye||String|public
com.uchihaultimate.core.EyeData|blindMask||int|public
com.uchihaultimate.eyes.Eye|type||EyeType|public
com.uchihaultimate.eyes.Eye|owner||String|public
com.uchihaultimate.eyes.EyeType|id||String|public
com.edotensei.eyes.ClientEyeCache|get|(UUID)|PlayerEyes|public static
com.edotensei.eyes.PlayerEyes|left||Eye|public
com.edotensei.eyes.PlayerEyes|right||Eye|public
com.edotensei.eyes.Eye|type||EyeType|public
com.edotensei.eyes.Eye|owner||String|public
com.edotensei.eyes.EyeType|id||String|public
br.com.narutoto.rinnegan.client.ClientState|rinnegan||boolean|public static
br.com.narutoto.rinnegan.client.ClientState|gaki||boolean|public static
br.com.narutoto.rinnegan.client.ClientState|bodies||boolean|public static
br.com.narutoto.rinnegan.client.ClientState|COOLDOWNS||int[]|public static
br.com.narutoto.rinnegan.client.ClientState|selected||int|public static
br.com.narutoto.rinnegan.core.Technique|path||PathId|public
br.com.narutoto.rinnegan.core.Technique|key||String|public
br.com.narutoto.rinnegan.core.Technique|cost||double|public
br.com.narutoto.rinnegan.core.Technique|nativeManaged||boolean|public
br.com.narutoto.rinnegan.core.PathId|key||String|public
dev.rinneganpaths.ClientEvents|selected||int|static
dev.rinneganpaths.Abilities|IDS||String[]|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|clan||String|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|mission||String|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|grade||int|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|rep||int|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|progress||int|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|goal||int|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|revProgress||int|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|revGoal||int|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|revolt||boolean|public static
com.narutotoaddon.clanexpansion.client.ClientClanData|traitor||boolean|public static
com.narutotoaddon.clanexpansion.clan.Clan|byId|(String)|Clan|public static
com.narutotoaddon.clanexpansion.clan.Clan|displayName|()|MutableComponent|public
com.narutotoaddon.clanexpansion.clan.ClanGrade|byLevel|(int)|ClanGrade|public static
com.narutotoaddon.clanexpansion.clan.ClanGrade|display|()|Component|public
com.narutotoaddon.clanexpansion.clan.ClanService|repTitle|(int)|Component|public static
com.edotensei.reanim.ClientReanimationCache|get|(int)|State|public static
com.edotensei.reanim.ClientReanimationCache.State|dissolving|()|boolean|public
br.nwar.mc.Net|requestPanel|()|void|public static
com.uchihaultimate.mangekyou.CharacterSusanoo|||class|
com.narutotoaddon.mangekyou.ActivationFx|||class|
""";

    public static void main(String[] args) throws Exception {
        List<Path> all;
        try (var s = Files.walk(Path.of(args[0]))) {
            all = s.filter(p -> p.toString().endsWith(".java") && p.toString().contains("src/main/java/")).toList();
        }
        var compiler = ToolProvider.getSystemJavaCompiler();
        var fm = compiler.getStandardFileManager(null, null, null);
        int bad = 0, total = 0;
        for (String line : SPEC.strip().split("\n")) {
            String[] c = line.split("\\|", -1);
            total++;
            boolean nested = c[0].endsWith(".State");
            String outer = nested ? c[0].substring(0, c[0].lastIndexOf('.')) : c[0];
            var files = all.stream().filter(p -> p.toString().endsWith("src/main/java/" + outer.replace('.', '/') + ".java")).toList();
            int good = 0;
            for (Path file : files) {
                var task = (JavacTask) compiler.getTask(null, fm, d -> {}, null, null, fm.getJavaFileObjects(file));
                ClassTree type = (ClassTree) task.parse().iterator().next().getTypeDecls().get(0);
                if (nested) type = type.getMembers().stream().filter(m -> m instanceof ClassTree k && k.getSimpleName().contentEquals("State"))
                        .map(m -> (ClassTree) m).findFirst().orElse(null);
                if (type != null && (c[1].isEmpty() || type.getMembers().stream().anyMatch(m -> matches(m, c)))) good++;
            }
            if (files.isEmpty() || good != files.size()) {
                bad++;
                System.out.println("FALHOU " + line + "  (arquivos=" + files.size() + ", ok=" + good + ")");
            }
        }
        System.out.println((total - bad) + "/" + total + " pontos conferidos");
        System.exit(bad == 0 ? 0 : 1);
    }

    static boolean matches(Tree m, String[] c) {
        ModifiersTree mods;
        String type;
        if (m instanceof VariableTree v && c[2].isEmpty() && v.getName().contentEquals(c[1])) {
            mods = v.getModifiers();
            type = v.getType().toString();
        } else if (m instanceof MethodTree f && !c[2].isEmpty() && f.getName().contentEquals(c[1])
                && c[2].equals("(" + String.join(",", f.getParameters().stream().map(p -> p.getType().toString()).toList()) + ")")) {
            mods = f.getModifiers();
            type = String.valueOf(f.getReturnType());
        } else {
            return false;
        }
        for (String want : c[4].split(" "))
            if (!mods.getFlags().contains(Modifier.valueOf(want.toUpperCase()))) return false;
        return type.equals(c[3]);
    }
}
