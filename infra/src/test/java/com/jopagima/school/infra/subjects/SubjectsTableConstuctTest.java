package com.jopagima.school.infra.subjects;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import software.amazon.awscdk.Stack;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;


public class SubjectsTableConstuctTest {

    private Template template;

    @BeforeEach 
    void setUp() {
        Stack stack = new Stack();
        new SubjectsTableConstruct(stack, "SubjectsTable");
        template = Template.fromStack(stack);
    }


    @Test
    void createsOnDemandTableWithCompositeKey() {

        template.hasResourceProperties("AWS::DynamoDB::Table", 
            Map.of(
                "TableName", "SubjectsTable",
                "BillingMode", "PAY_PER_REQUEST",
                "KeySchema", Match.arrayWith(List.of(
                    Map.of("AttributeName", "PK", "KeyType", "HASH"),
                    Map.of("AttributeName", "SK", "KeyType", "RANGE")
                )),
                "AttributeDefinitions", Match.arrayWith(List.of(
                    Map.of("AttributeName", "PK", "AttributeType", "S"),
                        Map.of("AttributeName", "SK", "AttributeType", "S")
                ))
            )
        );        
    }

    @Test
    void createsSubjectCoursesIndexWithKeysOnlyProjection() {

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
