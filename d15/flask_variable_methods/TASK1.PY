
from flask import Flask

# Create Flask application
app = Flask(__name__)

# Square route
@app.route("/square/<int:number>")
def square(number):
    result = number * number
    return f"The square of {number} is {result}"


# Run application
if __name__ == "__main__":
    app.run(debug=True)
