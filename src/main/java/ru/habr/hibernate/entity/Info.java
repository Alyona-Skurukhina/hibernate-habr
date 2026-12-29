package ru.habr.hibernate.entity;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Objects;


@Entity
@Table(name = "infos")
@Getter
@Setter
@NoArgsConstructor
public class Info {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "image_url", length = 512)
    private String imageUrl;

    @Column(name = "full_text_url", length = 512)
    private String fullTextUrl;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publication_id", nullable = false, unique = true)
    private Publication publication;

    @Override
    public boolean equals(Object obj){
        if (this == obj) return true;
        if (!(obj instanceof Info other)) return false;
        return id != null && Objects.equals(id, other.id);
    }
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
