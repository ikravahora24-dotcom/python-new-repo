class Temperature:
    def __init__(self, degree):
        self.celsius = degree

    @property
    def celsius(self):
        return self.__celsius

    @celsius.setter
    def celsius(self, degree):
        if degree < -273.15:
            raise ValueError("Invalid temperature!")
        self.__celsius = degree

    @property
    def kelvin(self):
        return self.celsius + 273.15


t = Temperature(30)

print("Celsius:", t.celsius)
print("Kelvin:", t.kelvin)

try:
    t.celsius = -280
except ValueError as error:
    print(error)