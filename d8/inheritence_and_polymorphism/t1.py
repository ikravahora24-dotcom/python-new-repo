class Person:
    def __init__(self, name, age):
        self.name = name
        self.age = age

    def display_person(self):
        print("Name:", self.name)
        print("Age:", self.age)


class Student(Person):
    def __init__(self, name, age, course):
        super().__init__(name, age)
        self.course = course

    def study(self):
        print(self.name, "is studying", self.course)


print("========== TASK 1: PERSON AND STUDENT ==========")

s1 = Student("Rahul", 20, "BCA")

s1.display_person()
print("Course:", s1.course)
s1.study()

