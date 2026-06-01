import java.util.List;
import model.Book;
import orm.core.OrmException;
import orm.repository.DBConfig;
import orm.repository.EntityManager;

public class Main {
    public static void main(String[] args) {
        try (var connection = DBConfig.getConnection()) {
            var em = new EntityManager(connection);
            em.createTable(Book.class);

            em.saveAll(List.of(
                    new Book("Clean Code", "Robert Martin", 2008, true),
                    new Book("Clean Architecture", "Robert Martin", 2017, true),
                    new Book("Effective Java", "Joshua Bloch", 2018, true),
                    new Book("Java Concurrency in Practice", "Brian Goetz", 2006, false),
                    new Book("Refactoring", "Martin Fowler", 1999, true)
            ));
            System.out.println("Saved 5 books, count = " + em.count(Book.class));

            System.out.println("Books by Robert Martin:");
            em.findAllWhere(Book.class, "author", "Robert Martin")
                    .forEach(b -> System.out.println("  " + b));

            var effective = em.findOneWhere(Book.class, "title", "Effective Java").orElseThrow();
            effective.setAvailable(false);
            System.out.println("update affected rows = " + em.update(effective));
            System.out.println("after update: " + em.findById(Book.class, effective.getId()).orElseThrow());

            System.out.println("delete affected rows = " + em.delete(effective));
            System.out.println("count after delete = " + em.count(Book.class));

            var before = em.count(Book.class);
            try {
                em.saveAll(List.of(
                        new Book("Valid Book", "Some Author", 2024, true),
                        new Book(null, "Broken Author", 2024, true)
                ));
            } catch (OrmException e) {
                System.out.println("Batch rolled back: " + e.getMessage());
            }
            System.out.println("count unchanged after rollback: " + before + " -> " + em.count(Book.class));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
