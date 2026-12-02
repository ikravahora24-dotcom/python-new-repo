class Library:
    def __init__(self):
        self.__book_list = []

    def add(self, book):
        self.__book_list.append(book)
        print(book, "successfully added.")

    def delete(self, book):
        if book in self.__book_list:
            self.__book_list.remove(book)
            print(book, "successfully deleted.")
        else:
            print("Book does not exist.")

    def display(self):
        print("\nAvailable Books:")

        if len(self.__book_list) == 0:
            print("No books available.")
        else:
            for item in self.__book_list:
                print(item)


lib = Library()

lib.add("Python")
lib.add("Java")
lib.add("C Programming")

lib.display()

lib.delete("Java")

lib.display()