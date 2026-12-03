from bs4 import BeautifulSoup

html_page = """
<html>
    <head><title>Course Syllabus</title></head>
    <body>
        <h3 class="section-title">Week 1 Topics</h3>
        <p class="topic">Basic Syntax</p>
        <p class="topic">Data Structures</p>
        <h3 class="section-title">Week 2 Topics</h3>
        <p class="topic">File I/O</p>
        <p class="topic">Web scraping</p>
    </body>
</html>
"""

soup = BeautifulSoup(html_page, "html.parser")

topics = soup.find_all(class_="topic")

for topic in topics:
    print(topic.text)