package com.jopagima.school.infra.subjects;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.jopagima.school.infra.students.StudentsTableConstruct;

import software.amazon.awscdk.Stack;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;


public class SubjectsTableConstuctTest {
    @Test
    void createsOnDemandTableWithCompositeKey() {
        Stack stack = new Stack();
        new SubjectsTableConstruct(stack, "SubjectsTable");
        Template template = Template.fromStack(stack);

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
}
