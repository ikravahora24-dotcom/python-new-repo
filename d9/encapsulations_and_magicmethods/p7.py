
import time


class Timer:
    def __enter__(self):
        self.start_time = time.time()
        print("Timer started.")
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        end_time = time.time()
        total_time = end_time - self.start_time

        print("Timer stopped.")
        print("Time Taken:", total_time, "seconds")

        return False


print("\n========== TASK 7: TIMER ==========")

with Timer():
    total = 0

    for i in range(1000000):
        total += i

print("Loop completed.")
print("Final Total:", total)
