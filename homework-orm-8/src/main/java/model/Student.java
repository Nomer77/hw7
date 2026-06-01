package model;

import java.time.LocalDate;
import orm.annotation.Column;
import orm.annotation.Id;
import orm.annotation.Table;

@Table(name = "students")
public class Student {

    @Id
    private Long id;

    @Column
    private String name;

    @Column
    private int age;

    @Column
    private double grade;

    @Column
    private LocalDate enrollmentDate;

    public Student() {
    }

    public Student(String name, int age, double grade, LocalDate enrollmentDate) {
        this.name = name;
        this.age = age;
        this.grade = grade;
        this.enrollmentDate = enrollmentDate;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public double getGrade() {
        return grade;
    }

    public LocalDate getEnrollmentDate() {
        return enrollmentDate;
    }

    @Override
    public String toString() {
        return "Student{id=%d, name=%s, age=%d, grade=%s, enrollmentDate=%s}"
                .formatted(id, name, age, grade, enrollmentDate);
    }
}
