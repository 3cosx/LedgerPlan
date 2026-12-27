package cn.cosx.ledgerplan.business;

import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class BusinessArchitectureTest {
    private static final String ROOT = "cn.cosx.ledgerplan.business.";
    private static final Pattern DEPENDENCY = Pattern.compile("\\s+(\\S+)\\s+->\\s+(\\S+).*");

    @Test
    void businessPackagesHaveNoCyclesAndTransactionDomainStaysIndependent() throws Exception {
        var classes = Path.of(BusinessApplication.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var output = new StringWriter();
        var writer = new PrintWriter(output);
        int exit = ToolProvider.findFirst("jdeps").orElseThrow().run(writer, writer, "-q",
                "--ignore-missing-deps", "-verbose:package", "-filter:none", classes.toString());
        assertEquals(0, exit, output::toString);

        Map<String, Set<String>> dependencies = new HashMap<>();
        for (String line : output.toString().lines().toList()) {
            var match = DEPENDENCY.matcher(line);
            if (!match.matches() || !match.group(1).startsWith(ROOT)) {
                continue;
            }
            String source = match.group(1);
            String target = match.group(2);
            if (source.startsWith(ROOT + "transaction.domain")) {
                boolean usesOtherBusinessPackage = target.startsWith(ROOT)
                        && !target.startsWith(ROOT + "transaction.domain");
                boolean usesFramework = target.startsWith("org.springframework")
                        || target.startsWith("org.apache.dubbo") || target.startsWith("org.apache.ibatis")
                        || target.startsWith("com.baomidou.mybatisplus");
                assertFalse(usesOtherBusinessPackage || usesFramework, () -> source + " -> " + target);
            }
            if (target.startsWith(ROOT) && !feature(source).equals(feature(target))) {
                dependencies.computeIfAbsent(feature(source), ignored -> new HashSet<>()).add(feature(target));
            }
        }
        assertFalse(dependencies.isEmpty(), "jdeps did not report business package dependencies");
        dependencies.forEach((source, targets) -> targets.forEach(target ->
                assertFalse(reaches(dependencies, target, source, new HashSet<>()),
                        () -> "Business package cycle through " + source + " -> " + target)));
    }

    private String feature(String packageName) {
        return packageName.substring(ROOT.length()).split("\\.", 2)[0];
    }

    private boolean reaches(Map<String, Set<String>> dependencies, String current, String target, Set<String> visited) {
        if (current.equals(target)) {
            return true;
        }
        return visited.add(current) && dependencies.getOrDefault(current, Set.of()).stream()
                .anyMatch(next -> reaches(dependencies, next, target, visited));
    }
}
