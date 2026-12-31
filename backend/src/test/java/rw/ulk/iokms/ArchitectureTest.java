package rw.ulk.iokms;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * The three architecture rules of spec D1 §3.
 *
 * <p>Package layout: {@code rw.ulk.iokms.<module>.{domain, application, adapter.in.*,
 * adapter.out.*}}.
 */
@AnalyzeClasses(packages = "rw.ulk.iokms", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

  private static final String ROOT = "rw.ulk.iokms.";

  /** Rule 1: the domain knows no framework and no outer layer. */
  @ArchTest
  void domainIsPure(JavaClasses classes) {
    noClasses()
        .that()
        .resideInAPackage("..domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "org.springframework..",
            "jakarta.persistence..",
            "org.hibernate..",
            "..application..",
            "..adapter..")
        .as("Domain is pure: no Spring, JPA, application or adapter classes")
        .allowEmptyShould(true)
        .check(classes);
  }

  /**
   * Rule 2: each adapter (in.web, out.persistence, ...) talks only to the core, never to another.
   */
  @ArchTest
  void adaptersStayApart(JavaClasses classes) {
    slices()
        .matching(ROOT + "(*).adapter.(*).(*)..")
        .should()
        .notDependOnEachOther()
        .as("Adapters stay apart: no adapter-to-adapter calls")
        .allowEmptyShould(true)
        .check(classes);
  }

  /** Rule 3: a module uses another module only through its application or domain package. */
  @ArchTest
  void modulesStayDecoupled(JavaClasses classes) {
    classes()
        .that()
        .resideInAPackage(ROOT + "*..")
        .should(useOtherModulesOnlyThroughTheirCore())
        .as("Modules stay decoupled: other modules are used through application or domain only")
        .allowEmptyShould(true)
        .check(classes);
  }

  private static ArchCondition<JavaClass> useOtherModulesOnlyThroughTheirCore() {
    return new ArchCondition<>("use other modules only through their application or domain") {
      @Override
      public void check(JavaClass origin, ConditionEvents events) {
        String fromModule = moduleOf(origin.getPackageName());
        for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
          String target = dependency.getTargetClass().getPackageName();
          String toModule = moduleOf(target);
          boolean otherModule = !toModule.isEmpty() && !toModule.equals(fromModule);
          if (otherModule && target.startsWith(ROOT + toModule + ".adapter")) {
            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
          }
        }
      }
    };
  }

  /** Returns the module name ("knowledge") of a package, or "" when outside any module. */
  private static String moduleOf(String packageName) {
    if (!packageName.startsWith(ROOT)) {
      return "";
    }
    String rest = packageName.substring(ROOT.length());
    int dot = rest.indexOf('.');
    return dot < 0 ? rest : rest.substring(0, dot);
  }
}
