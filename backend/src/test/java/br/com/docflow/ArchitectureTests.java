package br.com.docflow;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

class ArchitectureTests {

    @Test
    @DisplayName("Os módulos de operações, identidade e armazenamento respeitam suas fronteiras")
    void verifiesModuleBoundaries() {
        var modules = ApplicationModules.of(DocFlowApplication.class);

        assertThat(modules.getModuleByName("operations")).isPresent();
        assertThat(modules.getModuleByName("identity")).isPresent();
        assertThat(modules.getModuleByName("storage")).isPresent();
        modules.verify();
    }

    @Test
    @DisplayName("O domínio depende apenas de Java e do domínio, e a aplicação independe da infraestrutura")
    void enforcesHexagonalDependencyDirection() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("br.com.docflow");

        noClasses().that().resideInAPackage("br.com.docflow.(*)..domain..")
                .should().dependOnClassesThat().resideOutsideOfPackages("java..", "br.com.docflow.(*)..domain..")
                .allowEmptyShould(true)
                .check(classes);

        noClasses().that().resideInAPackage("br.com.docflow.(*)..application..")
                .should().dependOnClassesThat().resideInAPackage("br.com.docflow.(*)..infrastructure..")
                .allowEmptyShould(true)
                .check(classes);
    }
}
