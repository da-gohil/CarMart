package com.carmart.search;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SearchCriteriaTest {
    final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    SearchCriteria page(int page, int size) {
        return new SearchCriteria(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, page, size);
    }

    @Test
    void pagesBeyondTheElasticsearchWindowAreInvalid() {
        assertThat(validator.validate(page(199, 50))).isEmpty();    // hits 9,951–10,000
        assertThat(validator.validate(page(200, 50))).isNotEmpty(); // would need hit 10,050
    }
}
