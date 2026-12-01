package com.ganeum;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

// 모듈끼리는 상대 모듈 최상위 패키지에 공개한 것만 쓰고, 서로 순환하지 않는다.
class ModularityTest {

    private static final ApplicationModules MODULES = ApplicationModules.of(GaneumServerApplication.class);

    @Test
    void modulesUseOnlyWhatOtherModulesPublish() {
        MODULES.verify();
    }
}
