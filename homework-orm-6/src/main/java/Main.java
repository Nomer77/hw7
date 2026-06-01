import model.Student;
import orm.repository.DBConfig;
import orm.repository.EntityManager;

public class Main {
    public static void main(String[] args) {
        try (var connection = DBConfig.getConnection()) {
            var em = new EntityManager(connection);
            em.createTable(Student.class);

            var students = new Student[]{
                    new Student("Иван Иванов", 20, 4.5),
                    new Student("Мария Петрова", 21, 4.9),
                    new Student("Олег Сидоров", 19, 3.7)
            };

            for (var student : students) {
                var id = em.save(student);
                System.out.println("Saved id=" + id + " -> " + student);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
