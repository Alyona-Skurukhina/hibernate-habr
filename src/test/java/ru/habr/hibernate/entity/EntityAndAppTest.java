package ru.habr.hibernate.entity;

import org.junit.jupiter.api.Test;
import ru.habr.hibernate.HabrApplication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EntityAndAppTest {

    @Test
    void authorEntity_shouldSupportEqualsHashCodeAndPublicationHelpers() {
        Author a1 = new Author();
        a1.setNickname("dev_user");
        a1.setName("Developer");
        a1.setRating(new BigDecimal("15.5"));
        a1.setFollowersCount(120);

        Author a2 = new Author();
        assertNotEquals(a1, a2);

        a1.setId(10L);
        a2.setId(10L);

        Author a3 = new Author();
        a3.setId(20L);

        assertEquals(a1, a1);
        assertEquals(a1, a2);
        assertEquals(a1.hashCode(), a2.hashCode());
        assertNotEquals(a1, a3);
        assertNotEquals(a1, null);
        assertNotEquals(a1, "string");
        assertNotNull(a1.toString());

        Publication pub = new Publication();
        pub.setTitle("Test Pub");
        a1.addPublication(pub);
        assertTrue(a1.getPublications().contains(pub));
        assertSame(a1, pub.getAuthor());

        a1.removePublication(pub);
        assertFalse(a1.getPublications().contains(pub));
        assertNull(pub.getAuthor());
    }

    @Test
    void categoryEntity_shouldSupportEqualsHashCodeAndPublicationHelpers() {
        Category c1 = new Category();
        c1.setSlug("java");
        c1.setTitle("Java");

        Category c2 = new Category();
        assertNotEquals(c1, c2);

        c1.setId(10L);
        c2.setId(10L);

        Category c3 = new Category();
        c3.setId(20L);

        assertEquals(c1, c1);
        assertEquals(c1, c2);
        assertEquals(c1.hashCode(), c2.hashCode());
        assertNotEquals(c1, c3);
        assertNotEquals(c1, null);
        assertNotEquals(c1, "string");
        assertNotNull(c1.toString());

        Publication pub = new Publication();
        pub.setTitle("Java Pub");
        pub.addCategory(c1);
        assertTrue(c1.getPublications().contains(pub));
        assertTrue(pub.getCategories().contains(c1));

        pub.removeCategory(c1);
        assertFalse(c1.getPublications().contains(pub));
        assertFalse(pub.getCategories().contains(c1));
    }

    @Test
    void commentAndInfoEntities_shouldSupportEqualsHashCodeAndRelations() {
        Publication pub = new Publication();
        pub.setTitle("Article");

        Info info1 = new Info();
        info1.setFullTextUrl("https://" + "habr.com");
        info1.setImageUrl("https://" + "habr.com");
        pub.setInfo(info1);

        Info info2 = new Info();
        assertNotEquals(info1, info2);

        info1.setId(5L);
        info2.setId(5L);

        assertEquals(info1, info1);
        assertEquals(info1, info2);
        assertEquals(info1.hashCode(), info2.hashCode());
        assertNotEquals(info1, null);
        assertNotEquals(info1, "string");
        assertNotNull(info1.toString());
        assertSame(pub, info1.getPublication());

        Comment comment1 = new Comment();
        comment1.setText("Хороший разбор");
        comment1.setCreatedAt(LocalDateTime.of(2026, 5, 12, 10, 0));

        Comment comment2 = new Comment();
        assertNotEquals(comment1, comment2);

        comment1.setId(7L);
        comment2.setId(7L);

        pub.addComment(comment1);
        assertTrue(pub.getComments().contains(comment1));
        assertSame(pub, comment1.getPublication());

        assertEquals(comment1, comment1);
        assertEquals(comment1, comment2);
        assertEquals(comment1.hashCode(), comment2.hashCode());
        assertNotEquals(comment1, null);
        assertNotEquals(comment1, "string");
        assertNotNull(comment1.toString());

        pub.removeComment(comment1);
        assertFalse(pub.getComments().contains(comment1));
        assertNull(comment1.getPublication());
    }

    @Test
    void publicationEntity_shouldSupportEqualsHashCodeAndToString() {
        Publication p1 = new Publication();
        p1.setTitle("First");

        Publication p2 = new Publication();
        assertNotEquals(p1, p2);

        Set<Publication> set = new HashSet<>();
        set.add(p1);
        assertTrue(set.contains(p1));

        p1.setId(100L);
        p2.setId(100L);
        assertTrue(set.contains(p1));

        Publication p3 = new Publication();
        p3.setId(999L);

        assertEquals(p1, p1);
        assertEquals(p1, p2);
        assertEquals(p1.hashCode(), p2.hashCode());
        assertNotEquals(p1, p3);
        assertNotEquals(p1, null);
        assertNotEquals(p1, "string");
        assertNotNull(p1.toString());
    }

    @Test
    void application_shouldInstantiateCleanly() {
        HabrApplication app = new HabrApplication();
        assertNotNull(app);
    }
}
