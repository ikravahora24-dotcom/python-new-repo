class Inventory:
    def __init__(self):
        self.__items = []

    def add_item(self, item):
        self.__items.append(item)

    def __len__(self):
        return len(self.__items)

    def __getitem__(self, index):
        return self.__items[index]


print("\n========== TASK 3: INVENTORY ==========")

stock = Inventory()

stock.add_item("Laptop")
stock.add_item("Keyboard")
stock.add_item("Mouse")
stock.add_item("Monitor")

print("Total Items:", len(stock))

print("Item at index 0:", stock[0])
print("Item at index 1:", stock[1])
print("Item at index 2:", stock[2])
print("Item at index 3:", stock[3])