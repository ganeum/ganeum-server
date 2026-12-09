package com.ganeum.catalog.search;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.miscellaneous.PerFieldAnalyzerWrapper;
import org.apache.lucene.analysis.ngram.NGramTokenizer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.LongField;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.StoredFields;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.BoostQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.apache.lucene.store.Directory;

public final class SearchIndexSnapshot {

    private static final String TYPE = "type";
    private static final String ID = "id";
    private static final String CATEGORY_ID = "categoryId";
    private static final String NAME_BIGRAM = "nameBigram";
    private static final String NAME_UNIGRAM = "nameUnigram";
    private static final String ALIAS_BIGRAM = "aliasBigram";
    private static final String ALIAS_UNIGRAM = "aliasUnigram";
    private static final String EXACT_NAME = "exactName";
    private static final String EXACT_ALIAS = "exactAlias";

    // 글자 하나 일치는 한 글자 검색어와 오타를 살리는 정도로만 점수에 넣는다.
    private static final float UNIGRAM_BOOST = 0.3f;

    // 이름이나 별칭이 검색어와 똑같으면 글자 조각이 더 많이 겹치는 다른 결과보다 앞선다.
    private static final float EXACT_BOOST = 5f;

    private static final Analyzer ANALYZER = new PerFieldAnalyzerWrapper(
            ngramAnalyzer(2), Map.of(NAME_UNIGRAM, ngramAnalyzer(1), ALIAS_UNIGRAM, ngramAnalyzer(1)));

    private final String catalogVersion;
    private final DirectoryReader reader;
    private final IndexSearcher searcher;
    private final Map<Long, SearchableItem> itemsById;
    private final Map<Long, SearchableProduct> productsById;

    private SearchIndexSnapshot(
            String catalogVersion,
            DirectoryReader reader,
            Map<Long, SearchableItem> itemsById,
            Map<Long, SearchableProduct> productsById) {
        this.catalogVersion = catalogVersion;
        this.reader = reader;
        this.searcher = new IndexSearcher(reader);
        this.itemsById = itemsById;
        this.productsById = productsById;
    }

    public static SearchIndexSnapshot build(
            String catalogVersion, List<SearchableItem> items, List<SearchableProduct> products) {
        Map<Long, SearchableItem> itemsById =
                items.stream().collect(Collectors.toMap(SearchableItem::id, Function.identity()));
        Map<Long, SearchableProduct> productsById = products.stream()
                .filter(product -> itemsById.containsKey(product.itemId()))
                .collect(Collectors.toMap(SearchableProduct::id, Function.identity()));
        try {
            Directory directory = new ByteBuffersDirectory();
            try (IndexWriter writer = new IndexWriter(directory, new IndexWriterConfig(ANALYZER))) {
                for (SearchableItem item : itemsById.values()) {
                    writer.addDocument(
                            document(SearchResultType.ITEM, item.id(), item.categoryId(), item.name(), item.aliases()));
                }
                for (SearchableProduct product : productsById.values()) {
                    SearchableItem item = itemsById.get(product.itemId());
                    writer.addDocument(document(
                            SearchResultType.PRODUCT, product.id(), item.categoryId(), product.name(), item.aliases()));
                }
            }
            return new SearchIndexSnapshot(catalogVersion, DirectoryReader.open(directory), itemsById, productsById);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public String catalogVersion() {
        return catalogVersion;
    }

    public boolean tryRetain() {
        return reader.tryIncRef();
    }

    public void release() {
        try {
            reader.decRef();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public List<SearchResult> search(String query, Long categoryId, int limit) {
        String normalizedQuery = SearchText.normalize(query);
        if (normalizedQuery.isEmpty()) {
            return List.of();
        }
        try {
            ScoreDoc[] hits = searcher.search(luceneQuery(normalizedQuery, categoryId), limit).scoreDocs;
            if (hits.length == 0) {
                return List.of();
            }
            float topScore = hits[0].score;
            StoredFields storedFields = searcher.storedFields();
            List<SearchResult> results = new ArrayList<>();
            for (ScoreDoc hit : hits) {
                Document document = storedFields.document(hit.doc);
                double score = Math.round(hit.score / topScore * 100) / 100.0;
                results.add(toResult(document, normalizedQuery, score));
            }
            results.sort(Comparator.comparingDouble(SearchResult::score)
                    .reversed()
                    .thenComparing(SearchResult::type)
                    .thenComparingLong(SearchIndexSnapshot::resultId));
            return results;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Query luceneQuery(String normalizedQuery, Long categoryId) {
        BooleanQuery.Builder gramQuery = new BooleanQuery.Builder();
        float unigramBoost = 1f;
        if (normalizedQuery.length() >= 2) {
            addTerms(gramQuery, NAME_BIGRAM, ALIAS_BIGRAM, normalizedQuery, 1f);
            unigramBoost = UNIGRAM_BOOST;
        }
        addTerms(gramQuery, NAME_UNIGRAM, ALIAS_UNIGRAM, normalizedQuery, unigramBoost);

        BooleanQuery.Builder query = new BooleanQuery.Builder().add(gramQuery.build(), BooleanClause.Occur.MUST);
        query.add(
                new BoostQuery(new TermQuery(new Term(EXACT_NAME, normalizedQuery)), EXACT_BOOST),
                BooleanClause.Occur.SHOULD);
        query.add(
                new BoostQuery(new TermQuery(new Term(EXACT_ALIAS, normalizedQuery)), EXACT_BOOST),
                BooleanClause.Occur.SHOULD);
        if (categoryId != null) {
            query.add(LongField.newExactQuery(CATEGORY_ID, categoryId), BooleanClause.Occur.FILTER);
        }
        return query.build();
    }

    private static void addTerms(
            BooleanQuery.Builder query, String nameField, String aliasField, String normalizedQuery, float boost) {
        for (String gram : grams(nameField, normalizedQuery)) {
            query.add(new BoostQuery(new TermQuery(new Term(nameField, gram)), boost), BooleanClause.Occur.SHOULD);
            query.add(new BoostQuery(new TermQuery(new Term(aliasField, gram)), boost), BooleanClause.Occur.SHOULD);
        }
    }

    private static List<String> grams(String field, String text) {
        List<String> grams = new ArrayList<>();
        try (TokenStream tokens = ANALYZER.tokenStream(field, text)) {
            CharTermAttribute term = tokens.addAttribute(CharTermAttribute.class);
            tokens.reset();
            while (tokens.incrementToken()) {
                grams.add(term.toString());
            }
            tokens.end();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return grams;
    }

    private SearchResult toResult(Document document, String normalizedQuery, double score) {
        SearchResultType type = SearchResultType.valueOf(document.get(TYPE));
        long id = document.getField(ID).numericValue().longValue();
        if (type == SearchResultType.ITEM) {
            SearchableItem item = itemsById.get(id);
            Match match = match(item.name(), item.aliases(), normalizedQuery);
            return new SearchResult(type, match.type(), score, match.alias(), itemSummary(item), null);
        }
        SearchableProduct product = productsById.get(id);
        SearchableItem item = itemsById.get(product.itemId());
        Match match = match(product.name(), item.aliases(), normalizedQuery);
        return new SearchResult(
                type,
                match.type(),
                score,
                match.alias(),
                itemSummary(item),
                new SearchResult.ProductSummary(product.id(), product.name(), product.specLabel()));
    }

    private static Match match(String name, List<String> aliases, String normalizedQuery) {
        if (SearchText.normalize(name).contains(normalizedQuery)) {
            return new Match(MatchType.EXACT, null);
        }
        for (String alias : aliases) {
            String normalizedAlias = SearchText.normalize(alias);
            if (normalizedAlias.contains(normalizedQuery)
                    || (normalizedAlias.length() >= 2 && normalizedQuery.contains(normalizedAlias))) {
                return new Match(MatchType.ALIAS, alias);
            }
        }
        return new Match(MatchType.FUZZY, null);
    }

    private static SearchResult.ItemSummary itemSummary(SearchableItem item) {
        return new SearchResult.ItemSummary(item.id(), item.name(), item.iconKey());
    }

    private static long resultId(SearchResult result) {
        if (result.product() == null) {
            return result.item().id();
        }
        return result.product().id();
    }

    private static Document document(
            SearchResultType type, long id, long categoryId, String name, List<String> aliases) {
        Document document = new Document();
        document.add(new StringField(TYPE, type.name(), Field.Store.YES));
        document.add(new StoredField(ID, id));
        document.add(new LongField(CATEGORY_ID, categoryId, Field.Store.NO));
        String normalizedName = SearchText.normalize(name);
        document.add(new StringField(EXACT_NAME, normalizedName, Field.Store.NO));
        document.add(new TextField(NAME_BIGRAM, normalizedName, Field.Store.NO));
        document.add(new TextField(NAME_UNIGRAM, normalizedName, Field.Store.NO));
        for (String alias : aliases) {
            String normalizedAlias = SearchText.normalize(alias);
            if (type == SearchResultType.ITEM) {
                document.add(new StringField(EXACT_ALIAS, normalizedAlias, Field.Store.NO));
            }
            document.add(new TextField(ALIAS_BIGRAM, normalizedAlias, Field.Store.NO));
            document.add(new TextField(ALIAS_UNIGRAM, normalizedAlias, Field.Store.NO));
        }
        return document;
    }

    private static Analyzer ngramAnalyzer(int gramSize) {
        return new Analyzer() {
            @Override
            protected TokenStreamComponents createComponents(String fieldName) {
                return new TokenStreamComponents(new NGramTokenizer(gramSize, gramSize));
            }
        };
    }

    private record Match(MatchType type, String alias) {}
}
