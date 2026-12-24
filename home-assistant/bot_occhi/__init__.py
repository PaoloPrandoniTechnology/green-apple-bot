"""Eventi della guardia e diretta del bot, solo per gli adulti di casa: chi ha una «persona» in Home Assistant collegata al proprio utente.
Chiosco, ospiti e altri utenti ricevono 403 anche chiedendo a mano. Niente viene registrato qui: la diretta passa e basta."""
import asyncio
import logging

import voluptuous as vol
from aiohttp import ClientError, ClientTimeout, WSMsgType, web

from homeassistant.components.http import HomeAssistantView
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers.aiohttp_client import async_get_clientsession

DOMAIN = "bot_occhi"
CONFIG_SCHEMA = vol.Schema({DOMAIN: vol.Schema({vol.Required("memoria"): cv.url})}, extra=vol.ALLOW_EXTRA)
LOG = logging.getLogger(__name__)
COSE = {"video": {1, 2}, "audio": {3}, "tutto": {1, 2, 3}}          # primo byte di ogni pezzo: 1 immagine, 2 immagine capovolta, 3 suono
RINNOVO = 10          # ogni quanti secondi si ripete al bot che qualcuno guarda: se smette di sentirlo chiude da solo
MASSIMO = 30 * 60


def adulto(hass, request):
    """L'utente, se è una persona di casa; altrimenti 403."""
    utente = request["hass_user"]
    if not any(s.attributes.get("user_id") == utente.id for s in hass.states.async_all("person")):
        raise web.HTTPForbidden
    return utente


async def async_setup(hass, config):
    diretta = Diretta(hass)
    memoria = config[DOMAIN]["memoria"].rstrip("/")
    for vista in (Elenco(hass, memoria), Pezzo(hass, memoria), Cancella(hass, memoria), Pesa(hass, memoria), Guarda(hass, diretta), Manda(hass, diretta)):
        hass.http.register_view(vista)
    return True


class _Memoria(HomeAssistantView):
    requires_auth = True

    def __init__(self, hass, memoria):
        self.hass, self.memoria = hass, memoria

    async def chiedi(self, metodo, dove, **altro):
        try:
            async with async_get_clientsession(self.hass).request(metodo, f"{self.memoria}/{dove}", timeout=ClientTimeout(total=15), **altro) as r:
                return web.Response(status=r.status, body=await r.read(), content_type=r.content_type, headers={"Cache-Control": "private, no-store"})
        except (ClientError, asyncio.TimeoutError):
            raise web.HTTPBadGateway from None


class Elenco(_Memoria):
    url = "/api/bot_occhi/eventi/{prima}"
    name = "api:bot_occhi:eventi"

    async def get(self, request, prima):
        adulto(self.hass, request)
        return await self.chiedi("GET", f"eventi/{int(prima) if prima.isdecimal() else 0}")


class Pezzo(_Memoria):
    url = "/api/bot_occhi/evento/{numero}/{cosa}"
    name = "api:bot_occhi:evento"

    async def get(self, request, numero, cosa):
        adulto(self.hass, request)
        if not numero.isdecimal() or cosa not in ("foto", "audio"):
            raise web.HTTPNotFound
        return await self.chiedi("GET", f"eventi/{numero}/{cosa}")


class Cancella(_Memoria):
    url = "/api/bot_occhi/cancella/{numero}"
    name = "api:bot_occhi:cancella"

    async def post(self, request, numero):
        adulto(self.hass, request)
        if numero != "tutti" and not numero.isdecimal():
            raise web.HTTPNotFound
        return await self.chiedi("POST", "eventi/cancella", json={"tutti": True} if numero == "tutti" else {"id": int(numero)})


class Pesa(_Memoria):
    url = "/api/bot_occhi/pesa/{numero}/{quanto}"
    name = "api:bot_occhi:pesa"

    async def post(self, request, numero, quanto):
        adulto(self.hass, request)
        if not numero.isdecimal() or quanto not in ("1", "2", "3"):
            raise web.HTTPNotFound
        return await self.chiedi("POST", "eventi/pesa", json={"id": int(numero), "importanza": int(quanto)})


class Diretta:
    """Chi guarda e chi trasmette. Il bot si collega solo quando qualcuno guarda."""

    def __init__(self, hass):
        self.hass = hass
        self.chi = {}          # collegamento → (cosa, nome, coda)
        self.giro = None

    def avvisa(self):
        serve = set().union(*(COSE[c] for c, _, _ in self.chi.values())) if self.chi else set()
        self.hass.bus.async_fire("bot_diretta", {"video": 1 in serve, "audio": 3 in serve, "chi": ", ".join(sorted({n for _, n, _ in self.chi.values()}))})

    async def ripeti(self):
        while self.chi:
            self.avvisa()
            await asyncio.sleep(RINNOVO)

    def entra(self, ws, cosa, nome):
        coda = asyncio.Queue(12)
        self.chi[ws] = (cosa, nome, coda)
        if self.giro is None or self.giro.done():
            self.giro = self.hass.async_create_background_task(self.ripeti(), "bot_occhi diretta")
        else:
            self.avvisa()
        return coda

    def esce(self, ws):
        if self.chi.pop(ws, None):
            self.avvisa()

    def passa(self, pezzo):
        for cosa, _, coda in self.chi.values():
            if pezzo[0] in COSE[cosa]:
                while coda.full():          # chi è lento perde i pezzi vecchi, non resta indietro
                    coda.get_nowait()
                coda.put_nowait(pezzo)


class _Diretta(HomeAssistantView):
    requires_auth = True

    def __init__(self, hass, diretta):
        self.hass, self.diretta = hass, diretta


class Guarda(_Diretta):
    url = "/api/bot_occhi/diretta/{cosa}"
    name = "api:bot_occhi:diretta"

    async def get(self, request, cosa):
        utente = adulto(self.hass, request)
        if cosa not in COSE:
            raise web.HTTPNotFound
        ws = web.WebSocketResponse(heartbeat=20, compress=False)
        await ws.prepare(request)
        coda = self.diretta.entra(ws, cosa, utente.name)
        LOG.info("diretta %s aperta da %s", cosa, utente.name)

        async def spedisci():
            try:
                while True:
                    await ws.send_bytes(await coda.get())
            except (ConnectionError, RuntimeError):          # ha chiuso la pagina
                pass

        lavoro = self.hass.async_create_background_task(spedisci(), "bot_occhi spedisci")
        try:
            async with asyncio.timeout(MASSIMO):
                async for _ in ws:
                    pass
        except TimeoutError:
            await ws.close()
        finally:
            self.diretta.esce(ws)
            lavoro.cancel()
        return ws


class Manda(_Diretta):
    url = "/api/bot_occhi/manda"
    name = "api:bot_occhi:manda"

    async def get(self, request):
        if not adulto(self.hass, request).is_admin:
            raise web.HTTPForbidden
        ws = web.WebSocketResponse(heartbeat=20, compress=False, max_msg_size=500_000)
        await ws.prepare(request)
        async for m in ws:
            if m.type is WSMsgType.BINARY and m.data and m.data[0] in COSE["tutto"]:
                self.diretta.passa(m.data)
        return ws
