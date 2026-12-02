class Stack:
    def __init__(self):
        self.__items = []

    def push(self, item):
        self.__items.append(item)
        print(item, "added to stack.")

    def pop(self):
        if len(self.__items) > 0:
            return self.__items.pop()
        else:
            print("Stack is empty.")
            return None

    def __str__(self):
        return "Stack: " + str(self.__items)


print("\n========== TASK 5: STACK ==========")

s = Stack()

s.push(10)
s.push(20)
s.push(30)

print(s)

removed = s.pop()
print("Removed Item:", removed)

print(s)