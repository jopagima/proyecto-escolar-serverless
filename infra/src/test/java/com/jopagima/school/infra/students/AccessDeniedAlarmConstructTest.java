package com.jopagima.school.infra.students;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;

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
        template.hasResourceProperties("AWS::CloudWatch::Alarm", Map.of(
            "Threshold", 10,
            "EvaluationPeriods", 3,
            "DatapointsToAlarm", 2,
            "ComparisonOperator", "GreaterThanOrEqualToThreshold"
        ));
    }

    @Test
    void treatsMissingDataAsNotBreaching() {
        template.hasResourceProperties("AWS::CloudWatch::Alarm", Map.of(
            "TreatMissingData", "notBreaching"
        ));
    }

    @Test
    void notifiesTheSharedAlertsTopic() {
        template.resourceCountIs("AWS::SNS::Topic", 1);
        Set<String> keySetTopic = template.findResources("AWS::SNS::Topic").keySet();
        assertEquals(1, keySetTopic.size());
        String idTopic = keySetTopic.iterator().next();
        template.hasResourceProperties(
            "AWS::CloudWatch::Alarm",
            Map.of(
                "AlarmActions",
                List.of(
                    Map.of("Ref", idTopic)
                )
            )
        );
    }    
    
}
