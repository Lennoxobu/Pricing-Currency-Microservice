package dev.golibe_fx.pricing_currency_microservice.domain.specification;


import java.util.Objects;
import java.util.function.Predicate;

/**
 * Abstract base class for domain specifications.
 *
 * Provides reusable composition logic for combining specifications
 * using AND, OR, and NOT.
 *
 * @param <T> the aggregate root or entity type
 */
public abstract class BaseSpecification<T> implements Specification<T> {

    /**
     * Implement this to define your specific domain rule.
     *
     * @param candidate the object to evaluate
     * @return true if the specification is satisfied, false otherwise
     */
    @Override
    public abstract boolean isSatisfiedBy(T candidate);

    /**
     * Build a specification from a simple Java Predicate.
     *
     * @param predicate a Java predicate
     * @param <T> the aggregate type
     * @return a Specification instance wrapping the predicate
     */
    public static <T> Specification<T> fromPredicate(Predicate<T> predicate) {
        Objects.requireNonNull(predicate, "Predicate cannot be null");
        return predicate::test;
    }
}
