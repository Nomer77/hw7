import java.time.LocalDate;
import model.Student;
import orm.repository.DBConfig;
import orm.repository.EntityManager;

public class Main {
    public static void main(String[] args) {
        try (var connection = DBConfig.getConnection()) {
            var em = new EntityManager(connection);
            em.createTable(Student.class);

            em.save(new Student("Иван Иванов", 20, 4.5, LocalDate.of(2021, 9, 1)));
            em.save(new Student("Мария Петрова", 21, 4.9, LocalDate.of(2020, 9, 1)));
            var third = new Student("Олег Сидоров", 19, 3.7, LocalDate.of(2022, 9, 1));
            em.save(third);

            System.out.println("findById(" + third.getId() + ") = "
                    + em.findById(Student.class, third.getId()));

            System.out.println("findAll:");
            em.findAll(Student.class).forEach(s -> System.out.println("  " + s));

            System.out.println("findById(999) = " + em.findById(Student.class, 999L));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
