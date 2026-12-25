"""Che canzone è? Legge un WAV da stdin e scrive su stdout che cosa risponde Shazam. Gira da solo, con ShazamIO (vedi installa.sh), solo quando serve.
L'audio resta qui, in memoria: fuori va solo l'impronta (i punti più forti dello spettro), da cui la voce non si può riascoltare."""
import asyncio, json, sys


def scegli(r):
    """Solo quello che serve; {} se non l'ha trovata."""
    t = r.get("track")
    if not t:
        return {}
    dati = {m.get("title"): m.get("text") for s in t.get("sections", []) if s.get("type") == "SONG" for m in s.get("metadata", [])}
    return {"chiave": str(t["key"]), "titolo": t["title"], "artista": t.get("subtitle") or "", "album": dati.get("Album") or "", "anno": dati.get("Released") or "",
            "copertina": (t.get("images") or {}).get("coverart") or ""}


async def main(wav):
    from aiohttp_retry import ExponentialRetry
    from shazamio import HTTPClient, Shazam
    # di suo riproverebbe venti volte: chi ha chiesto la canzone non può aspettare
    async with HTTPClient(retry_options=ExponentialRetry(attempts=2, max_timeout=3)) as c:
        return scegli(await Shazam(language="en-US", endpoint_country="IT", http_client=c).recognize(wav))


if __name__ == "__main__":
    print(json.dumps(asyncio.run(main(sys.stdin.buffer.read()))))
