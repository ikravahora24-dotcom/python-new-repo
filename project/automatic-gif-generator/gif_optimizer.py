from PIL import Image
from pathlib import Path


def optimize_gif(input_path, output_path=None):
    input_path = Path(input_path)

    if not input_path.exists():
        raise FileNotFoundError("GIF file not found.")

    if output_path is None:
        output_path = input_path.with_name(
            input_path.stem + "_optimized.gif"
        )

    output_path = Path(output_path)

    with Image.open(input_path) as gif:

        frames = []

        try:
            durations = []

            for index in range(gif.n_frames):
                gif.seek(index)

                frame = gif.convert("RGB")
                frames.append(frame.copy())

                durations.append(
                    gif.info.get("duration", 100)
                )

            frames[0].save(
                output_path,
                save_all=True,
                append_images=frames[1:],
                duration=durations,
                loop=gif.info.get("loop", 0),
                optimize=True
            )

        finally:
            for frame in frames:
                frame.close()

    return output_path