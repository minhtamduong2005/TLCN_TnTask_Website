package com.tntask;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Cổng quy ước phân lớp của backend (docs/CODING_CONVENTION.md, mã C-ARCH-*).
 * Mỗi quy tắc đã được thử một vi phạm cố ý để thấy đỏ (ghi trong docs/CONVENTION_AUDIT.md).
 */
class ConventionArchTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.tntask");
    }

    // C-ARCH-01
    @Test
    void controllerKhongPhuThuocRepository() {
        noClasses().that().resideInAPackage("..controller..")
                .should().dependOnClassesThat().resideInAPackage("..repository..")
                .check(classes);
    }

    // C-ARCH-02
    @Test
    void tangDuoiKhongPhuThuocController() {
        noClasses().that().resideInAnyPackage("..entity..", "..repository..", "..service..")
                .should().dependOnClassesThat().resideInAPackage("..controller..")
                .check(classes);
    }

    // C-ARCH-03
    @Test
    void repositoryKhongPhuThuocService() {
        noClasses().that().resideInAPackage("..repository..")
                .should().dependOnClassesThat().resideInAPackage("..service..")
                .check(classes);
    }

    // C-ARCH-04
    @Test
    void chiDungTransactionalCuaSpring() {
        noClasses().should().dependOnClassesThat().haveFullyQualifiedName("jakarta.transaction.Transactional")
                .check(classes);
    }

    // C-ARCH-05
    @Test
    void controllerKhongCoTransactional() {
        noClasses().that().resideInAPackage("..controller..")
                .should().beAnnotatedWith("org.springframework.transaction.annotation.Transactional")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.transaction.annotation.Transactional")
                .check(classes);
    }

    // C-ARCH-06
    @Test
    void moiRestControllerCoTag() {
        classes().that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
                .and().resideInAPackage("..modules..")
                .should().beAnnotatedWith("io.swagger.v3.oas.annotations.tags.Tag")
                .check(classes);
    }

    // C-ARCH-07
    @Test
    void moiEndpointCoOperation() {
        methods().that().areDeclaredInClassesThat().resideInAPackage("..modules..controller..")
                .and(new com.tngtech.archunit.base.DescribedPredicate<JavaMethod>("là endpoint") {
                    @Override
                    public boolean test(JavaMethod m) {
                        return m.getAnnotations().stream().anyMatch(a -> a.getRawType().getName()
                                .matches("org[.]springframework[.]web[.]bind[.]annotation[.](Get|Post|Put|Patch|Delete)Mapping"));
                    }
                })
                .should().beAnnotatedWith("io.swagger.v3.oas.annotations.Operation")
                .check(classes);
    }

    // C-ARCH-08: chỉ ai/client được tham chiếu GroqAiClient; ngoài ai, không ai tự gọi nhà cung cấp AI
    @Test
    void chiAiClientDungGroq() {
        noClasses().that().resideOutsideOfPackage("com.tntask.modules.ai.client..")
                .should().dependOnClassesThat().haveSimpleName("GroqAiClient")
                .check(classes);
    }

    // C-ARCH-09 (C-SEC-23)
    @Test
    void meetingServiceKhongTuDoThanhVienDuAn() {
        noClasses().that().resideInAPackage("com.tntask.modules.meeting.service..")
                .should().dependOnClassesThat().haveSimpleName("ProjectMemberRepository")
                .check(classes);
    }

    // C-ARCH-10: task không phụ thuộc dashboard (dashboard đọc task, không ngược lại; K12 đã chuyển 2 projection).
    // Các module khác phụ thuộc lẫn nhau tự do nên không đặt quy tắc "không vòng" toàn cục (44 vi phạm).
    @Test
    void taskKhongPhuThuocDashboard() {
        noClasses().that().resideInAPackage("com.tntask.modules.task..")
                .should().dependOnClassesThat().resideInAPackage("com.tntask.modules.dashboard..")
                .check(classes);
    }

    // C-ARCH-11: DTO/entity không nằm ngoài gói đã quy định của module
    @Test
    void entityTrongGoiEntity() {
        classes().that().areAnnotatedWith("jakarta.persistence.Entity")
                .should().resideInAPackage("..entity..")
                .check(classes);
    }

}
