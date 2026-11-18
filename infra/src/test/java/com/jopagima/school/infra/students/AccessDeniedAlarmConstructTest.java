package com.jopagima.school.infra.students;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import software.amazon.awscdk.Stack;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;
import software.amazon.awscdk.services.sns.Topic;

public class AccessDeniedAlarmConstructTest {
    private Template template;

    @BeforeEach
    void synthesiceConstruct() {
        Stack stack = new Stack();
        Topic topic = new Topic(stack, "TestAlertsTopic");
        new AccessDeniedAlarmConstruct(stack, "AccessDeniedAlarmConstruct", topic);
        template = Template.fromStack(stack);
    }
    
    @Test
    void watchesTheTotalAccessDeniedMetricWithoutDimensions() {

        template.resourceCountIs("AWS::CloudWatch::Alarm", 1);

        template.hasResourceProperties("AWS::CloudWatch::Alarm", Map.of(
            "Namespace", "SchoolPlatform/Access",
            "MetricName", "AccessDenied",
            "Statistic", "Sum",
            "Period", 300
        ));
               
        template.hasResourceProperties("AWS::CloudWatch::Alarm", 
            Map.of("Dimensions", Match.absent())
        );
    }
    
    @Test
    void raisesWhenTwoOfTheLastThreePeriodsReachTenDenials() {
        // TODO 1: assert with hasResourceProperties on "AWS::CloudWatch::Alarm" that:
        //         Threshold is 10, EvaluationPeriods is 3, DatapointsToAlarm is 2
        //         and ComparisonOperator is "GreaterThanOrEqualToThreshold"
        template.hasResourceProperties("AWS::CloudWatch::Alarm", Map.of(
            "Threshold", 10,
            "EvaluationPeriods", 3,
            "DatapointsToAlarm", 2,
            "ComparisonOperator", "GreaterThanOrEqualToThreshold"
        ));
    }
    
}
