package com.carmart.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextTest {
    @Test
    void stripsMarkupKeepsText() {
        assertThat(Text.clean("<script>alert(1)</script>Hi <b>there</b>")).isEqualTo("Hi there");
        assertThat(Text.clean("Tom & Jerry")).isEqualTo("Tom & Jerry");
        assertThat(Text.clean("line one\nline two")).isEqualTo("line one\nline two");
        assertThat(Text.clean("   ")).isNull();
        assertThat(Text.clean(null)).isNull();
    }
}
