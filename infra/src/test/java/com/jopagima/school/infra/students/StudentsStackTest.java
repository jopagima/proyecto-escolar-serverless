package com.jopagima.school.infra.students;

import java.util.Map;

import org.junit.jupiter.api.Test;

import software.amazon.awscdk.App;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.assertions.Template;

public class StudentsStackTest {
    
    @Test
    void deploysTheOperationalAlarmsAndTheirTopic() {
        App app = new App();
        StudentsStack stack = new StudentsStack(app, "TestStudentsStack", StackProps.builder().build());
        Template template = Template.fromStack(stack);
        template.resourceCountIs("AWS::CloudWatch::Alarm", 3);
        template.resourceCountIs("AWS::SNS::Topic", 1);
        template.hasResourceProperties("AWS::CloudWatch::Alarm", Map.of(
                "Namespace", "SchoolPlatform/Access",
                "MetricName", "AccessDenied"
            ));
        }
}
