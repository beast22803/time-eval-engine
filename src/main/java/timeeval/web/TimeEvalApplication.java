package timeeval.web;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot application for the REST layer. Only this package is scanned by Spring;
 * the engine, rules and loaders are plain Java and are simply called from the controller.
 */
@SpringBootApplication
public class TimeEvalApplication {
}
