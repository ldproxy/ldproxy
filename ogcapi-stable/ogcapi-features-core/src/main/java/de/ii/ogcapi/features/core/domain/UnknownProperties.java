/*
 * Copyright 2026 interactive instruments GmbH
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package de.ii.ogcapi.features.core.domain;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Describes properties of a filter that are not queryables, with the queryables the client probably
 * meant: those that differ only in case, are within a small edit distance or contain the unknown
 * name (or are contained in it). When no queryable is close to one of the unknown properties, the
 * queryables are listed instead.
 */
public final class UnknownProperties {

  static final int MAX_SUGGESTIONS = 3;
  static final int MAX_LISTED_QUERYABLES = 30;
  private static final int MIN_CONTAINED_LENGTH = 4;

  private UnknownProperties() {}

  /**
   * @param unknown the properties that are not queryables
   * @param queryables the queryables
   * @return the unknown properties, separated by commas, each followed by the queryables the client
   *     probably meant, e.g. {@code bouwjaar (did you mean 'oorspronkelijkBouwjaar'?)}
   */
  public static String describe(List<String> unknown, Collection<String> queryables) {
    return unknown.stream()
        .map(
            property -> {
              List<String> suggestions = suggestions(property, queryables);
              return suggestions.isEmpty()
                  ? property
                  : String.format(
                      "%s (did you mean %s?)",
                      property,
                      suggestions.stream()
                          .map(suggestion -> "'" + suggestion + "'")
                          .collect(Collectors.joining(" or ")));
            })
        .collect(Collectors.joining(", "));
  }

  /**
   * @param unknown the properties that are not queryables
   * @param queryables the queryables
   * @return a sentence with the queryables, if no queryable is close to one of the unknown
   *     properties; with many queryables only their number
   */
  public static Optional<String> queryablesHint(
      List<String> unknown, Collection<String> queryables) {
    if (unknown.stream().allMatch(property -> !suggestions(property, queryables).isEmpty())) {
      return Optional.empty();
    }
    if (queryables.isEmpty()) {
      return Optional.of("There are no queryables.");
    }
    if (queryables.size() > MAX_LISTED_QUERYABLES) {
      return Optional.of(
          String.format(
              "There are %d queryables, see the queryables resource.", queryables.size()));
    }
    return Optional.of(
        String.format(
            "The queryables are: %s.",
            queryables.stream().sorted().distinct().collect(Collectors.joining(", "))));
  }

  /**
   * @param unknown the properties that are not queryables
   * @param queryables the queryables
   * @return {@link #describe}, followed by a period and the {@link #queryablesHint}, if any
   */
  public static String message(List<String> unknown, Collection<String> queryables) {
    return describe(unknown, queryables)
        + "."
        + queryablesHint(unknown, queryables).map(hint -> " " + hint).orElse("");
  }

  static List<String> suggestions(String property, Collection<String> queryables) {
    String name = property.toLowerCase(Locale.ROOT);
    int maxDistance = name.length() <= MIN_CONTAINED_LENGTH ? 1 : 2;

    return queryables.stream()
        .distinct()
        .map(
            queryable -> {
              String candidate = queryable.toLowerCase(Locale.ROOT);
              int distance = distance(name, candidate, maxDistance);
              if (distance <= maxDistance) {
                return new Suggestion(queryable, distance);
              }
              if (contains(candidate, name) || contains(name, candidate)) {
                return new Suggestion(queryable, maxDistance + 1);
              }
              return null;
            })
        .filter(Objects::nonNull)
        .sorted(
            Comparator.comparingInt(Suggestion::rank)
                .thenComparingInt(
                    suggestion -> Math.abs(suggestion.queryable().length() - property.length()))
                .thenComparing(Suggestion::queryable))
        .limit(MAX_SUGGESTIONS)
        .map(Suggestion::queryable)
        .toList();
  }

  private static boolean contains(String longer, String shorter) {
    return shorter.length() >= MIN_CONTAINED_LENGTH && longer.contains(shorter);
  }

  // Levenshtein distance; returns max + 1 as soon as the distance exceeds max
  private static int distance(String a, String b, int max) {
    if (Math.abs(a.length() - b.length()) > max) {
      return max + 1;
    }
    int[] previous = new int[b.length() + 1];
    int[] current = new int[b.length() + 1];
    for (int j = 0; j <= b.length(); j++) {
      previous[j] = j;
    }
    for (int i = 1; i <= a.length(); i++) {
      current[0] = i;
      int rowMin = current[0];
      for (int j = 1; j <= b.length(); j++) {
        int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
        current[j] =
            Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
        rowMin = Math.min(rowMin, current[j]);
      }
      if (rowMin > max) {
        return max + 1;
      }
      int[] swap = previous;
      previous = current;
      current = swap;
    }
    return Math.min(previous[b.length()], max + 1);
  }

  private record Suggestion(String queryable, int rank) {}
}
