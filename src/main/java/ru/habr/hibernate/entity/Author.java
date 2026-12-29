package ru.habr.hibernate.entity;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "authors")
@Getter
@Setter
@NoArgsConstructor
public class Author {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nickname", length = 64, nullable = false)
    private String nickname;

    @Column(name = "name", length = 128, nullable = false)
    private String name;

    @Column(name = "rating", precision = 6, scale = 2)
    private BigDecimal rating;

    @Column(name = "followers_count")
    private Integer followersCount;

    @OneToMany(mappedBy = "author", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Publication> publications = new ArrayList<>();

    public void addPublication(Publication publication) {
        if (publication != null){
            this.publications.add(publication);
            publication.setAuthor(this);
        }
    }

    public void removePublication(Publication publication){
        if (publication != null){
            this.publications.remove(publication);
            publication.setAuthor(null);
        }
    }

    @Override
    public boolean equals(Object obj){
        if (this == obj) return true;
        if (!(obj instanceof Author other)) return false;
        return id != null && Objects.equals(id, other.id);
    }
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
