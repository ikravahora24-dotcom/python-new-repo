#file = open("my_story.txt","a")
#file.write("2026-07-22 \n")
#file.close()
#print("fourth line appended successfully!")
#file = open("my_story.txt","r")
#for line in file :
    #print(line,end="")
#  file.close()
with open("my_story.txt","a") as file :
        file.write("2026-07-22 \n")
        print("date appended successfully!")
        with open("my_story.txt","r") as file :
            for line in file :
                print(line,end="")
