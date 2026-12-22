package com.carmart.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.json.JsonData;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ListingSearchService {

    /** Facet name → keyword field. Facet filters go in post_filter so each facet's counts ignore its own selection. */
    static final Map<String, String> FACETS = new LinkedHashMap<>();
    static {
        FACETS.put("make", "make");
        FACETS.put("model", "model");
        FACETS.put("bodyType", "bodyType");
        FACETS.put("fuel", "fuel");
        FACETS.put("transmission", "transmission");
        FACETS.put("drivetrain", "drivetrain");
        FACETS.put("condition", "condition");
    }

    private final ElasticsearchClient es;

    public ListingSearchService(ElasticsearchClient es) { this.es = es; }

    public SearchResult search(SearchCriteria c) {
        try {
            var response = es.search(buildRequest(c), ListingDocument.class);
            var cards = response.hits().hits().stream().map(h -> SearchResult.ListingCard.of(h.source())).toList();
            long total = response.hits().total() == null ? cards.size() : response.hits().total().value();
            Map<String, List<SearchResult.FacetBucket>> facets = new LinkedHashMap<>();
            FACETS.keySet().forEach(name -> {
                var agg = response.aggregations().get(name).filter().aggregations().get("values").sterms();
                facets.put(name, agg.buckets().array().stream()
                        .map((StringTermsBucket b) -> new SearchResult.FacetBucket(b.key().stringValue(), b.docCount()))
                        .toList());
            });
            int size = c.sizeOrDefault();
            return new SearchResult(cards, c.pageOrDefault(), size, total, (int) Math.ceil(total / (double) size), facets);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    SearchRequest buildRequest(SearchCriteria c) {
        Map<String, List<String>> selected = selectedFacets(c);
        return SearchRequest.of(s -> {
            s.index(SearchIndexer.INDEX)
             .query(baseQuery(c))
             .postFilter(facetFilter(selected, null))
             .from(c.pageOrDefault() * c.sizeOrDefault())
             .size(c.sizeOrDefault())
             .trackTotalHits(t -> t.enabled(true))
             .sort(sort(c));
            FACETS.forEach((name, field) -> s.aggregations(name, Aggregation.of(a -> a
                    .filter(facetFilter(selected, name))
                    .aggregations("values", sub -> sub.terms(t -> t.field(field).size(name.equals("model") ? 50 : 30))))));
            return s;
        });
    }

    private static Query baseQuery(SearchCriteria c) {
        return Query.of(q -> q.bool(b -> {
            if (c.q() != null && !c.q().isBlank()) {
                b.must(m -> m.multiMatch(mm -> mm.query(c.q().trim())
                        .fields("title^3", "make.text^2", "model.text^2", "trim", "bodyType", "features", "description")
                        .type(TextQueryType.BestFields).operator(Operator.And).fuzziness("AUTO")));
            }
            if (c.state() != null) b.filter(f -> f.term(t -> t.field("state").value(c.state())));
            range(b, "price", c.priceMin(), c.priceMax());
            range(b, "year", c.yearMin(), c.yearMax());
            range(b, "mileage", null, c.mileageMax());
            return b;
        }));
    }

    private static void range(co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery.Builder b,
                              String field, Integer min, Integer max) {
        if (min == null && max == null) return;
        b.filter(f -> f.range(r -> r.untyped(u -> {
            u.field(field);
            if (min != null) u.gte(JsonData.of(min));
            if (max != null) u.lte(JsonData.of(max));
            return u;
        })));
    }

    /** All selected facet filters except {@code exclude} (null = all of them). */
    private static Query facetFilter(Map<String, List<String>> selected, String exclude) {
        return Query.of(q -> q.bool(b -> {
            selected.forEach((name, values) -> {
                if (name.equals(exclude) || values.isEmpty()) return;
                b.filter(f -> f.terms(t -> t.field(FACETS.get(name))
                        .terms(v -> v.value(values.stream().map(FieldValue::of).toList()))));
            });
            return b;
        }));
    }

    static Map<String, List<String>> selectedFacets(SearchCriteria c) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("make", nz(c.make()));
        m.put("model", nz(c.model()));
        m.put("bodyType", nz(c.bodyType()));
        m.put("fuel", nz(c.fuel()));
        m.put("transmission", nz(c.transmission()));
        m.put("drivetrain", nz(c.drivetrain()));
        m.put("condition", nz(c.condition()));
        return m;
    }

    private static List<String> nz(List<String> l) {
        return l == null ? List.of() : l.stream().filter(v -> v != null && !v.isBlank()).toList();
    }

    private static List<SortOptions> sort(SearchCriteria c) {
        boolean hasQuery = c.q() != null && !c.q().isBlank();
        List<SortOptions> sorts = new ArrayList<>();
        switch (c.sortOrDefault()) {
            case "price_asc" -> sorts.add(field("price", SortOrder.Asc));
            case "price_desc" -> sorts.add(field("price", SortOrder.Desc));
            case "mileage_asc" -> sorts.add(field("mileage", SortOrder.Asc));
            case "year_desc" -> sorts.add(field("year", SortOrder.Desc));
            case "newest" -> { }
            default -> { if (hasQuery) sorts.add(SortOptions.of(s -> s.score(sc -> sc.order(SortOrder.Desc)))); }
        }
        sorts.add(field("publishedAt", SortOrder.Desc));
        sorts.add(field("id", SortOrder.Desc)); // stable paging
        return sorts;
    }

    private static SortOptions field(String name, SortOrder order) {
        return SortOptions.of(s -> s.field(f -> f.field(name).order(order).missing("_last")));
    }
}
