package com.jopagima.school.infra.pipeline;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import software.amazon.awscdk.App;
import software.amazon.awscdk.Stage;
import software.amazon.awscdk.cxapi.CloudAssembly;

public class SchoolServerlessStageTest {
    @Test 
    void deployStudentsAndSubjectsStacks() {
        // This test is just to ensure that the SchoolServerlessStage can be instantiated without errors.
       Stage stage = new SchoolServerlessStage(new App(), "TestStage");
       CloudAssembly assembly = stage.synth();

       List<String> stackNames = assembly.getStacks().stream()
           .map(cloudFormationStackArtifact -> cloudFormationStackArtifact.getStackName())
           .collect(Collectors.toList());


        assertTrue(stackNames.contains("TestStage-StudentsStack"), "Expected stack not found: Test-StudentsStack");
        assertTrue(stackNames.contains("TestStage-SubjectsStack"), "Expected stack not found: Test-SubjectsStack");
    }
}
