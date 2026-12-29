package com.ganeum;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;
import org.jooq.DSLContext;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

@AnalyzeClasses(packages = "com.ganeum", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule globalDoesNotDependOnDomains = noClasses()
            .that()
            .resideInAPackage("com.ganeum.global..")
            .should()
            .dependOnClassesThat(resideInAPackage("com.ganeum..").and(not(resideInAPackage("com.ganeum.global.."))))
            .because("global은 모든 도메인이 쓰는 공통 코드라 도메인을 몰라야 한다");

    @ArchTest
    static final ArchRule layersGoOneWay = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Controller")
            .definedBy("com.ganeum.*.controller..")
            .layer("Service")
            .definedBy("com.ganeum.*.service..")
            .layer("Repository")
            .definedBy("com.ganeum.*.repository..")
            .whereLayer("Controller")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("Service")
            .mayOnlyBeAccessedByLayers("Controller")
            .whereLayer("Repository")
            .mayOnlyBeAccessedByLayers("Service");

    @ArchTest
    static final ArchRule controllersDoNotUseEntities = noClasses()
            .that()
            .resideInAPackage("..controller..")
            .should()
            .dependOnClassesThat()
            .areAnnotatedWith(Entity.class)
            .because("컨트롤러는 서비스와 DTO만 쓴다");

    @ArchTest
    static final ArchRule controllersLiveInControllerPackage =
            classes().that().areAnnotatedWith(RestController.class).should().resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule servicesLiveInServicePackage =
            classes().that().areAnnotatedWith(Service.class).should().resideInAPackage("..service..");

    @ArchTest
    static final ArchRule jpaRepositoriesLiveInCommandPackage = classes()
            .that()
            .areAssignableTo(Repository.class)
            .and()
            .areInterfaces()
            .should()
            .resideInAPackage("..repository.command..");

    @ArchTest
    static final ArchRule onlyQueryAndBulkRepositoriesUseJooq = noClasses()
            .that()
            .resideOutsideOfPackages("..repository.query..", "..repository.bulk..", "com.ganeum.global.jooq..")
            .should()
            .dependOnClassesThat()
            .areAssignableTo(DSLContext.class);

    @ArchTest
    static final ArchRule entitiesLiveInEntityPackage =
            classes().that().areAnnotatedWith(Entity.class).should().resideInAPackage("..entity..");
}
