class Car:

    def __init__(self, brand, model, year):
        self.brand = brand
        self.model = model
        self.year = year

    def display_info(self):
        print(f"My car is a {self.brand} {self.model}, manufactured in {self.year}.")


# Creating three objects
car1 = Car("Toyota", "Fortuner", 2016)
car2 = Car("BMW", "X5", 2022)
car3 = Car("Tesla", "Model S", 2024)

# Calling the method
car1.display_info()
car2.display_info()
car3.display_info()