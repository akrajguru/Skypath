package com.skypath.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.benmanes.caffeine.cache.Cache;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

/** Runs against the real Spring context so the caching proxy around the search service is active. */
@SpringBootTest
class SearchCachingTest {

    private static final LocalDate DAY = LocalDate.of(2024, 3, 15);

    @Autowired
    private ItinerarySearchService searchService;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void clearCache() {
        cacheManager.getCache("searches").clear();
    }

    @Test
    void repeatedSearchIsServedFromTheCache() {
        List<Itinerary> first = searchService.search("JFK", "LAX", DAY);
        List<Itinerary> second = searchService.search("JFK", "LAX", DAY);

        assertThat(first).isNotEmpty();
        assertThat(second).isSameAs(first); // same object, so the search did not run again
    }

    @Test
    void differentSearchesAreCachedSeparately() {
        List<Itinerary> jfkLax = searchService.search("JFK", "LAX", DAY);
        List<Itinerary> jfkLaxNextDay = searchService.search("JFK", "LAX", DAY.plusDays(1));
        List<Itinerary> sfoNrt = searchService.search("SFO", "NRT", DAY);

        assertThat(jfkLaxNextDay).isNotSameAs(jfkLax);
        assertThat(sfoNrt).isNotSameAs(jfkLax);
        assertThat(searchService.search("JFK", "LAX", DAY)).isSameAs(jfkLax);
        assertThat(searchService.search("SFO", "NRT", DAY)).isSameAs(sfoNrt);
    }

    @Test
    void failedSearchesAreNotCached() {
        assertThatThrownBy(() -> searchService.search("XXX", "LAX", DAY)).isInstanceOf(SearchException.class);
        assertThatThrownBy(() -> searchService.search("XXX", "LAX", DAY)).isInstanceOf(SearchException.class);
        assertThat(nativeCache().estimatedSize()).isZero();
    }

    @Test
    void cacheNeverHoldsMoreThanTheConfiguredMaximum() {
        for (int i = 0; i < 150; i++) {
            searchService.search("JFK", "LAX", DAY.plusDays(i)); // 150 distinct keys
        }
        nativeCache().cleanUp(); // Caffeine evicts lazily; this forces pending evictions to run

        assertThat(nativeCache().estimatedSize()).isLessThanOrEqualTo(100);
    }

    @SuppressWarnings("rawtypes")
    private Cache nativeCache() {
        return (Cache) ((CaffeineCache) cacheManager.getCache("searches")).getNativeCache();
    }
}