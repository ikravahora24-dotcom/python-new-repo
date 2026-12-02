
# =======================================
# Employee Class (Encapsulation)
# ==========================================

class Employee:
    def __init__(self, salary):
        self.__salary = salary  # Private attribute

    # Getter method
    def get_salary(self):
        return self.__salary

    # Setter method
    def set_salary(self, new_salary):
        if new_salary > self.__salary:
            self.__salary = new_salary
            print("Salary increased successfully!")
        else:
            print("Invalid! Salary cannot be decreased.")


print("========== EMPLOYEE ==========")

emp = Employee(25000)

print("Original Salary:", emp.get_salary())

# Valid increase
emp.set_salary(30000)
print("Updated Salary:", emp.get_salary())

# Invalid decrease
emp.set_salary(20000)
print("Final Salary:", emp.get_salary())


