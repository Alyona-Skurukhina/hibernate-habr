package ru.habr.hibernate.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "publications")
@Getter
@Setter
@NoArgsConstructor
public class Publication {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", length = 255, nullable = false)
    private String title;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "reading_time")
    private Integer readingTime;

    @Column(name = "views_count")
    private Integer viewsCount;

    @Column(name = "preview_text", columnDefinition = "TEXT")
    private String previewText;

    @OneToOne(mappedBy = "publication", cascade = CascadeType.ALL, orphanRemoval = true)
    private Info info;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Author author;

    @ManyToMany
    @JoinTable(
            name = "publication_categories",
            joinColumns = @JoinColumn(name = "publication_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id")
    )
    private Set<Category> categories = new HashSet<>();

    @OneToMany(mappedBy = "publication", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Comment> comments = new ArrayList<>();

    public void setInfo(Info info) {
        this.info = info;
        if (info != null) {
            info.setPublication(this);
        }
    }

    public void addCategory(Category category){
        if (category != null){
            this.categories.add(category);
            category.getPublications().add(this);
        }
    }

    public void removeCategory(Category category){
        if (category != null){
            this.categories.remove(category);
            category.getPublications().remove(this);
        }
    }

    public void addComment(Comment comment){
        if (comment != null){
            this.comments.add(comment);
            comment.setPublication(this);
        }
    }

    public void removeComment(Comment comment){
        if (comment != null){
            this.comments.remove(comment);
            comment.setPublication(null);
        }
    }

    @Override
    public boolean equals(Object obj){
        if (this == obj) return true;
        if (!(obj instanceof Publication other)) return false;
        return id != null && Objects.equals(id, other.id);
    }
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

}
