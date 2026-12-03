
from flask import Flask

# Create Flask application
app = Flask(__name__)
# Create API status route
@app.route("/api/status")
def status():

    server_status = {
        "status": "active",
        "uptime": "24h",
        "version": 1.0
    }

    return server_status


# Run Flask server
if __name__ == "__main__":
    app.run(debug=True)
