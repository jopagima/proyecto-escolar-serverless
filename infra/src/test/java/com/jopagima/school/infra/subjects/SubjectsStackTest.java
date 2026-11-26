package com.jopagima.school.infra.subjects;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;



import software.amazon.awscdk.App;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;

public class SubjectsStackTest {
    @Test
    void createsTheSubjectsTableInTheRealStack() {
        Template template = Template.fromStack(new SubjectsStack(new App(), "SubjectsStack", null));

        template.resourceCountIs("AWS::DynamoDB::Table", 1);
        template.hasResourceProperties("AWS::DynamoDB::Table", Map.of(
                "GlobalSecondaryIndexes", Match.arrayWith(List.of(
                        Map.of(
                                "IndexName", "SubjectCoursesIndex",
                                "KeySchema", Match.arrayWith(List.of(
                                        Map.of("AttributeName", "GSI1PK", "KeyType", "HASH"),
                                        Map.of("AttributeName", "GSI1SK", "KeyType", "RANGE")
                                )),
                                "Projection", Map.of("ProjectionType", "KEYS_ONLY")
                        )
                ))
        ));
    }
}
