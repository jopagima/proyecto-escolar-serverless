package com.jopagima.school.infra.students;

import software.amazon.awscdk.Duration;
import software.amazon.awscdk.services.cloudwatch.Alarm;
import software.amazon.awscdk.services.cloudwatch.ComparisonOperator;
import software.amazon.awscdk.services.cloudwatch.CreateAlarmOptions;
import software.amazon.awscdk.services.cloudwatch.Metric;
import software.amazon.awscdk.services.cloudwatch.TreatMissingData;
import software.amazon.awscdk.services.cloudwatch.actions.SnsAction;
import software.amazon.awscdk.services.sns.Topic;
import software.constructs.Construct;

/**
 * AccessDeniedAlarmConstruct
 */
public class AccessDeniedAlarmConstruct extends Construct {

    private static final String NAMESPACE = "SchoolPlatform/Access";
    private static final String METRIC_NAME = "AccessDenied";
    
    public AccessDeniedAlarmConstruct(final Construct scope, final String id, final Topic alertsTopic) {
        super(scope, id);

        Metric totalAccessDeniedMetric = Metric.Builder.create()
            .namespace(NAMESPACE)
            .metricName(METRIC_NAME)
            .statistic("Sum")
            .period(Duration.minutes(5))
            .build();

        int threshold = 10;
        int evaluationPeriods = 3;
        int datapointsToAlarm = 2;
        Alarm alarm = totalAccessDeniedMetric.createAlarm(this, "AccessDeniedAlarm", 
            CreateAlarmOptions.builder()
                .threshold(threshold)
                .evaluationPeriods(evaluationPeriods)
                .datapointsToAlarm(datapointsToAlarm)
                .comparisonOperator(ComparisonOperator.GREATER_THAN_OR_EQUAL_TO_THRESHOLD)
                .treatMissingData(TreatMissingData.NOT_BREACHING)
                .build());

 
        alarm.addAlarmAction(new SnsAction(alertsTopic));   
    }

}
