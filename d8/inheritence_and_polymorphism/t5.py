class Vehicle:
    def __init__(self, brand):
        self.brand = brand


class Car(Vehicle):
    def __init__(self, brand, model):
        super().__init__(brand)
        self.model = model


class SportsCar(Car):
    def __init__(self, brand, model, speed):
        super().__init__(brand, model)
        self.speed = speed

    def display(self):
        print("Brand:", self.brand)
        print("Model:", self.model)
        print("Maximum Speed:", self.speed, "km/h")


print("\n==========  MULTILEVEL INHERITANCE ==========")

car1 = SportsCar("Ferrari", "SF90", 340)

car1.display()
