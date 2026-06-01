import java.util.List;
import model.RegistrationForm;
import orm.core.ValidationException;
import orm.repository.DBConfig;
import orm.repository.EntityManager;

public class Main {
    public static void main(String[] args) {
        try (var connection = DBConfig.getConnection()) {
            var em = new EntityManager(connection);
            em.createTable(RegistrationForm.class);

            var valid = new RegistrationForm("john_doe", "secret-password", 25);
            var id = em.save(valid);
            System.out.println("Saved valid form id=" + id);

            var invalid = new RegistrationForm("ab", null, 15);
            try {
                em.save(invalid);
            } catch (ValidationException e) {
                System.out.println("Invalid form rejected with violations:");
                e.violations().forEach(v -> System.out.println(
                        "  field=" + v.field()
                        + ", value=" + v.invalidValue()
                        + ", message=" + v.message()
                        + ", annotation=@" + v.annotation().getSimpleName()));
            }

            var before = em.count(RegistrationForm.class);
            try {
                em.saveAll(List.of(
                        new RegistrationForm("alice99", "strong-password", 30),
                        new RegistrationForm("x", "short", 200)
                ));
            } catch (ValidationException e) {
                System.out.println("Batch rejected, nothing saved. Violations:");
                e.violations().forEach(v -> System.out.println(
                        "  field=" + v.field() + ", message=" + v.message()));
            }
            System.out.println("count unchanged after rollback: " + before
                    + " -> " + em.count(RegistrationForm.class));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
