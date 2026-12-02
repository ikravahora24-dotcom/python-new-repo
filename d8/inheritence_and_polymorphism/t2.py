class Employee:
    def calculate_salary(self):
        return 30000


class Developer(Employee):
    def calculate_salary(self):
        base_salary = super().calculate_salary()
        bonus = 10000
        return base_salary + bonus


class Designer(Employee):
    def calculate_salary(self):
        base_salary = super().calculate_salary()
        bonus = 5000
        return base_salary + bonus


print("\n========== TASK 2: EMPLOYEE SALARY ==========")

emp = Employee()
dev = Developer()
des = Designer()

print("Employee Salary:", emp.calculate_salary())
print("Developer Salary:", dev.calculate_salary())
print("Designer Salary:", des.calculate_salary())
