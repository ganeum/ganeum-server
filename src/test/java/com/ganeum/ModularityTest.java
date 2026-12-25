package com.ganeum;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

    private static final ApplicationModules MODULES = ApplicationModules.of(GaneumServerApplication.class);

    @Test
    void modulesUseOnlyWhatOtherModulesPublish() {
        // when, then
        MODULES.verify();
    }
}
