import requests

def get_post_details(post_id):
    url = f"https://jsonplaceholder.typicode.com/posts/{post_id}"

    response = requests.get(url)

    return response.json()

post = get_post_details(12)

print("Post ID :", post["id"])
print("User ID :", post["userId"])
print("Title   :", post["title"])
print("Body    :", post["body"])