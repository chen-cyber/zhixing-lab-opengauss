package edu.ustb.lab;

import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import org.junit.jupiter.api.Test;

class BookingRulesTest {
    final Clock clock=Clock.fixed(Instant.parse("2026-12-03T00:00:00Z"),ZoneId.of("Asia/Shanghai"));
    @Test void acceptsHalfHourAndFourHourBoundary() {
        BookingRules.validate(LocalDateTime.parse("2026-12-04T08:00"),LocalDateTime.parse("2026-12-04T08:30"),clock);
        BookingRules.validate(LocalDateTime.parse("2026-12-04T18:00"),LocalDateTime.parse("2026-12-04T22:00"),clock);
    }
    @Test void rejectsPastCrossDayAndUnalignedTimes() {
        assertThrows(ApiError.class,()->BookingRules.validate(LocalDateTime.parse("2026-12-03T08:00"),LocalDateTime.parse("2026-12-03T09:00"),clock));
        assertThrows(ApiError.class,()->BookingRules.validate(LocalDateTime.parse("2026-12-04T21:00"),LocalDateTime.parse("2026-12-05T00:30"),clock));
        assertThrows(ApiError.class,()->BookingRules.validate(LocalDateTime.parse("2026-12-04T09:15"),LocalDateTime.parse("2026-12-04T10:15"),clock));
    }
    @Test void rejectsExcessiveAdvanceAndDuration() {
        assertThrows(ApiError.class,()->BookingRules.validate(LocalDateTime.parse("2027-01-03T09:00"),LocalDateTime.parse("2027-01-03T10:00"),clock));
        assertThrows(ApiError.class,()->BookingRules.validate(LocalDateTime.parse("2026-12-04T09:00"),LocalDateTime.parse("2026-12-04T13:30"),clock));
    }
    @Test void servletEscapesMarkup() {assertEquals("&lt;script&gt;&amp;&quot;&#39;",TeachingServlet.escape("<script>&\"'"));}
}
