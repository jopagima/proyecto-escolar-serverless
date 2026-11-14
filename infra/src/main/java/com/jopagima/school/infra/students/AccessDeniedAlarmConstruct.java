package com.jopagima.school.infra.students;

import java.util.Map;

import software.amazon.awscdk.Duration;
import software.amazon.awscdk.services.cloudwatch.Alarm;
import software.amazon.awscdk.services.cloudwatch.CreateAlarmOptions;
import software.amazon.awscdk.services.cloudwatch.Metric;
import software.amazon.awscdk.services.cloudwatch.TreatMissingData;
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

        Alarm alarm = totalAccessDeniedMetric.createAlarm(this, "AccessDeniedAlarm", 
            CreateAlarmOptions.builder()
                .threshold(1)
                .evaluationPeriods(1)
                .build());

        // TODO 3: leave alertsTopic unused for now: wiring it is step 4        
    }

}
