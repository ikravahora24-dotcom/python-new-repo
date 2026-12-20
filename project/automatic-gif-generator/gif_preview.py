from PIL import Image


def get_gif_information(gif_path):

    with Image.open(gif_path) as gif:

        return {
            "width": gif.width,
            "height": gif.height,
            "frames": gif.n_frames,
            "duration": gif.info.get("duration", 0),
            "loop": gif.info.get("loop", 0)
        }


def extract_preview_frame(gif_path):

    with Image.open(gif_path) as gif:

        gif.seek(0)

        return gif.convert("RGB").copy()