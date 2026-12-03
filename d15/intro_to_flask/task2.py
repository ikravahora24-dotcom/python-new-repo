from flask import Flask

app = Flask(__name__)

@app.route("/")
def home():
    return "Welcome to the homepage!"

@app.route("/contact")
def contact():
    return "Contact us at support@example.com"

@app.route("/help")
def help_page():
    return "This is the help page. How can we support you?"

if __name__ == "__main__":
    app.run(debug=True)