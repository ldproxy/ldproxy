/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.processes.features.app;

import de.ii.xtraplatform.cql.domain.And;
import de.ii.xtraplatform.cql.domain.ArrayLiteral;
import de.ii.xtraplatform.cql.domain.BinaryScalarOperation;
import de.ii.xtraplatform.cql.domain.BooleanValue2;
import de.ii.xtraplatform.cql.domain.Cql;
import de.ii.xtraplatform.cql.domain.Cql2Expression;
import de.ii.xtraplatform.cql.domain.CqlNode;
import de.ii.xtraplatform.cql.domain.CqlVisitorCopy;
import de.ii.xtraplatform.cql.domain.Eq;
import de.ii.xtraplatform.cql.domain.In;
import de.ii.xtraplatform.cql.domain.Neq;
import de.ii.xtraplatform.cql.domain.Not;
import de.ii.xtraplatform.cql.domain.Or;
import de.ii.xtraplatform.cql.domain.Property;
import de.ii.xtraplatform.cql.domain.Scalar;
import de.ii.xtraplatform.cql.domain.ScalarLiteral;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The filter of a selection in one of several collections. A property that the collection does not
 * have has no value, with the semantics of SQL: a comparison with it is unknown and selects
 * nothing, also when negated, and {@code IS NULL} holds. A property with a constant value in the
 * collection, such as the name of the object type, has that value, so that a condition on it is
 * decided before the features are queried.
 */
final class CollectionFilter {

  private CollectionFilter() {}

  /**
   * @param filter the filter of the selection
   * @param properties the properties that the collection can filter on
   * @param constants the properties with a constant value in the collection, and their values
   * @return the filter for the collection: the filter itself if it only uses properties of the
   *     collection, {@code FALSE} if it selects no feature of the collection, {@code TRUE} if it
   *     selects every feature, otherwise the reduced filter
   */
  static Cql2Expression of(
      Cql cql,
      Cql2Expression filter,
      Collection<String> properties,
      Map<String, String> constants) {
    Set<String> others =
        cql.findInvalidProperties(filter, properties).stream()
            .map(CollectionFilter::unquoted)
            .collect(Collectors.toSet());
    if (others.isEmpty()) {
      return filter;
    }

    Set<String> absent =
        others.stream()
            .filter(property -> !constants.containsKey(property))
            .collect(Collectors.toSet());
    Map<String, String> used =
        constants.entrySet().stream()
            .filter(entry -> others.contains(entry.getKey()))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

    Cql2Expression mapped = absent.isEmpty() ? filter : cql.mapAbsentProperties(filter, absent);
    if (!used.isEmpty()) {
      mapped = (Cql2Expression) mapped.accept(new ConstantsVisitor(used), true);
    }
    return simplify(mapped);
  }

  static boolean isFalse(Cql2Expression filter) {
    return filter instanceof BooleanValue2 value && Objects.equals(value.getValue(), false);
  }

  static boolean isTrue(Cql2Expression filter) {
    return filter instanceof BooleanValue2 value && Objects.equals(value.getValue(), true);
  }

  // evaluates the boolean literals and the comparisons of two literals; the remaining predicates
  // are kept
  static Cql2Expression simplify(Cql2Expression expression) {
    if (expression instanceof Not not) {
      Cql2Expression arg = simplify(not.getArgs().get(0));
      return arg instanceof BooleanValue2 ? BooleanValue2.of(!isTrue(arg)) : Not.of(arg);
    }
    if (expression instanceof And and) {
      return junction(and.getArgs(), false);
    }
    if (expression instanceof Or or) {
      return junction(or.getArgs(), true);
    }
    if ((expression instanceof Eq || expression instanceof Neq)
        && expression instanceof BinaryScalarOperation comparison
        && comparison.getArgs().stream().allMatch(ScalarLiteral.class::isInstance)) {
      List<Scalar> args = comparison.getArgs();
      boolean equal = sameValue((ScalarLiteral) args.get(0), (ScalarLiteral) args.get(1));
      return BooleanValue2.of(expression instanceof Eq == equal);
    }
    if (expression instanceof In in
        && in.getArgs().get(0) instanceof ScalarLiteral value
        && in.getArgs().get(1) instanceof ArrayLiteral list
        && list.getValue() instanceof List<?> values
        && values.stream().allMatch(ScalarLiteral.class::isInstance)) {
      return BooleanValue2.of(
          values.stream().anyMatch(element -> sameValue(value, (ScalarLiteral) element)));
    }
    return expression;
  }

  private static Cql2Expression junction(List<Cql2Expression> args, boolean isOr) {
    List<Cql2Expression> remaining = new ArrayList<>();
    for (Cql2Expression arg : args) {
      Cql2Expression simplified = simplify(arg);
      if (simplified instanceof BooleanValue2) {
        if (isTrue(simplified) == isOr) {
          return BooleanValue2.of(isOr);
        }
      } else {
        remaining.add(simplified);
      }
    }
    if (remaining.isEmpty()) {
      return BooleanValue2.of(!isOr);
    }
    if (remaining.size() == 1) {
      return remaining.get(0);
    }
    return isOr ? Or.of(remaining) : And.of(remaining);
  }

  private static boolean sameValue(ScalarLiteral a, ScalarLiteral b) {
    return Objects.equals(String.valueOf(a.getValue()), String.valueOf(b.getValue()));
  }

  private static String unquoted(String property) {
    return property.replaceAll("^\"|\"$", "");
  }

  // replaces the properties with a constant value by the value
  private static final class ConstantsVisitor extends CqlVisitorCopy {

    private final Map<String, String> constants;

    ConstantsVisitor(Map<String, String> constants) {
      super();
      this.constants = constants;
    }

    @Override
    public CqlNode visit(Property property, List<CqlNode> children) {
      String value = constants.get(unquoted(property.getName()));
      return Objects.isNull(value) ? property : ScalarLiteral.of(value);
    }
  }
}
