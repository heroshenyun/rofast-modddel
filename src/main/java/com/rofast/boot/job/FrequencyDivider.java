package com.rofast.boot.job;

import lombok.Data;

import java.util.function.Consumer;

/**
 * Periodic executor.
 * <br/>
 * This class implements the functionality of consuming code only once within the specified number of executions.
 */
@Data
@SuppressWarnings("rawtypes")
public class FrequencyDivider {

    /**
     * This field indicates how many times the current {@code PeriodJob} instance has been executed within one cycle.
     */
    private Integer number = 1;

    /**
     * This field indicates how many times a period needs to be executed.
     */
    private Integer period;

    /**
     * Construction method.
     * <br/>
     * Construct an instance of {@code PeriodJob} and initialize the period.
     *
     * @param period The number of times a period is executed.
     */
    public FrequencyDivider(Integer period) {
        this.period = period;
    }

    /**
     * Execution the specified method.
     * <br/>
     * This method will determine whether it has been executed in the current period of the current {@code PeriodJob}
     * instance.
     * If this method is not executed in the current period, the incoming code will be consumed.
     *
     * @param consumer The incoming code to be consumed.
     * @return If the incoming code is consumed in this execution, return true; otherwise, return false.
     */
    public boolean execute(Consumer consumer) {
        if (number < period) {
            number++;
            return false;
        }
        number = 1;
        consumer.accept(null);

        return true;
    }


}
