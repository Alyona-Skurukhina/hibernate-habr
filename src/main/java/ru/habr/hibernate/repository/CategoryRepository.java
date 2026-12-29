package ru.habr.hibernate.repository;

import org.hibernate.SessionFactory;
import ru.habr.hibernate.entity.Category;

import java.util.Optional;

public class CategoryRepository extends BaseRepository<Category, Long>{
    public CategoryRepository(SessionFactory sessionFactory) {
        super(sessionFactory, Category.class);
    }

    public Optional<Category> findBySlug(String slug){
        return getSession().createQuery("SELECT c FROM Category c WHERE c.slug = :slug", Category.class)
                .setParameter("slug", slug)
                .uniqueResultOptional();
    }
}


