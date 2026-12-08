package timeeval.web;

import timeeval.engine.Wage;

/** One wage as returned by the REST endpoint. */
public record WageResponse(String name, String period, String periodStart, long minutes) {

    static WageResponse from(Wage wage) {
        return new WageResponse(wage.name(), wage.period().name(), wage.periodStart().toString(),
                wage.duration().toMinutes());
    }
}
