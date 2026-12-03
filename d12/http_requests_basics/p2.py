import requests

url = "https://httpbin.org/status/404"

try:
    response = requests.get(url)

    print("Status Code:", response.status_code)

    if response.status_code == 200:
        print("Request Successful")
    elif response.status_code == 404:
        print("Error: Page Not Found")
    elif response.status_code == 403:
        print("Error: Access Forbidden")
    elif response.status_code == 500:
        print("Error: Internal Server Error")
    else:
        print("Unexpected Error Occurred")

except requests.exceptions.RequestException as e:
    print("Request Failed:", e)