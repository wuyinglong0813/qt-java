package com.quantumtrade.infra;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 架构与编码约束（ArchUnit）。
 *
 * <p>覆盖项目规约红线：
 * <ol>
 *   <li>禁止 {@code LocalDateTime.now()} / {@code Instant.now()} / {@code System.currentTimeMillis()}
 *       —— 强制注入 {@link java.time.Clock}</li>
 *   <li>DTO / 实体禁止使用 {@code double} / {@code float} 字段（金额价格因子统一用 BigDecimal 包装）</li>
 *   <li>{@code controller} 层禁止依赖 {@code infrastructure} 层（强制走 application/service）</li>
 *   <li>{@code domain} 层禁止依赖 {@code controller} / {@code infrastructure} 层</li>
 *   <li>禁止直接使用 {@code java.util.Date} / {@code java.sql.Date}（统一 Instant / LocalDate）</li>
 * </ol>
 *
 * <p>新模块加入时，将 {@link #BASE_PACKAGE} 改为各自模块根包；本测试默认扫描 {@code com.quantumtrade}。
 */
class ArchitectureTest {

    private static final String BASE_PACKAGE = "com.quantumtrade..";

    private static JavaClasses loadClasses() {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.quantumtrade");
    }

    @Test
    @DisplayName("[红线] 禁止 LocalDateTime.now() / Instant.now()（无参） / System.currentTimeMillis()")
    void forbidStaticNow() {
        JavaClasses classes = loadClasses();

        ArchRule rule = noClasses()
                .that().resideInAPackage(BASE_PACKAGE)
                .should().callMethod(java.time.LocalDateTime.class, "now")
                .orShould().callMethod(java.time.LocalDate.class, "now")
                .orShould().callMethod(java.time.Instant.class, "now")
                .orShould().callMethod(java.time.ZonedDateTime.class, "now")
                .orShould().callMethod(System.class, "currentTimeMillis")
                .orShould().callMethod(System.class, "nanoTime")
                .because("必须通过注入的 Clock 获取时间，确保可测试与可控的时间源");

        rule.check(classes);
    }

    @Test
    @DisplayName("[红线] 禁止字段使用 double / float（金额/价格/因子用 BigDecimal 包装类型）")
    void forbidDoubleFloatFields() {
        JavaClasses classes = loadClasses();

        ArchRule rule = noFields()
                .that().areDeclaredInClassesThat().resideInAPackage(BASE_PACKAGE)
                .and().areNotStatic()
                .should().haveRawType(double.class)
                .orShould().haveRawType(float.class)
                .orShould().haveRawType(Double.class)
                .orShould().haveRawType(Float.class)
                .because("金额/价格/因子值必须用 BigDecimal 包装类型，禁止 double/float（IEEE-754 精度问题）");

        rule.check(classes);
    }

    @Test
    @DisplayName("[红线] 禁止使用 java.util.Date / java.sql.Date")
    void forbidLegacyDate() {
        JavaClasses classes = loadClasses();

        ArchRule rule = noClasses()
                .that().resideInAPackage(BASE_PACKAGE)
                .should().dependOnClassesThat().haveFullyQualifiedName("java.util.Date")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("java.sql.Date")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("java.util.Calendar")
                .because("必须使用 java.time API（Instant / LocalDate / ZonedDateTime）");

        rule.check(classes);
    }

    @Test
    @DisplayName("[分层] domain 层禁止依赖 controller / infrastructure 层（infra-common 内为空规则，预备给业务模块）")
    void domainShouldNotDependOnControllerOrInfrastructure() {
        JavaClasses classes = loadClasses();

        ArchRule rule = noClasses()
                .that().resideInAnyPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage("..controller..", "..infrastructure..")
                .allowEmptyShould(true)
                .because("domain 层必须保持纯净，仅依赖 infra-common 与自身");

        rule.check(classes);
    }

    @Test
    @DisplayName("[分层] controller 层禁止直接依赖 infrastructure 层（必须走 application）")
    void controllerShouldNotDependOnInfrastructure() {
        JavaClasses classes = loadClasses();

        ArchRule rule = noClasses()
                .that().resideInAnyPackage("..controller..")
                .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..")
                .allowEmptyShould(true)
                .because("controller 必须保持薄，业务编排走 application 层");

        rule.check(classes);
    }

    @Test
    @DisplayName("[最佳实践] BigDecimal 字段必须有显式 scale 管理（提示性规则）")
    void bigDecimalFieldsExist() {
        // 此规则当前只校验「如果有 BigDecimal 字段，建议用 Money / Price / FactorValue 包装」
        // P0 阶段做提示，不阻断；后续可改为 should()
        JavaClasses classes = loadClasses();
        var bigDecimalFieldsExist = fields()
                .that().haveRawType(java.math.BigDecimal.class)
                .and().areDeclaredInClassesThat().resideInAPackage(BASE_PACKAGE)
                .should().beFinal()
                .orShould().beStatic()
                .allowEmptyShould(true)
                .as("BigDecimal 直接字段应优先使用 Money/Price/FactorValue 包装")
                .because("scale 管理避免散落");
        bigDecimalFieldsExist.check(classes);
    }
}
