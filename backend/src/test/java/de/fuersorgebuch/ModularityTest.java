package de.fuersorgebuch;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Module greifen nur über ihre öffentliche Schnittstelle aufeinander zu. */
class ModularityTest {

    private final ApplicationModules modules = ApplicationModules.of(FuersorgebuchApplication.class);

    @Test
    void verifiesModuleBoundaries() {
        modules.verify();
    }

    @Test
    void writesModuleDocumentation() {
        new Documenter(modules).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
