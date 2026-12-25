"""Eventi della guardia e diretta del bot, solo per gli adulti di casa: chi ha una «persona» in Home Assistant collegata al proprio utente.
Chiosco, ospiti e altri utenti ricevono 403 anche chiedendo a mano. Niente viene registrato qui: la diretta passa e basta."""
import asyncio
from datetime import timedelta
import logging
import time

import voluptuous as vol
from aiohttp import ClientError, ClientTimeout, WSMsgType, web

from homeassistant.components.http import HomeAssistantView
from homeassistant.core import callback
from homeassistant.util import dt as dt_util
from homeassistant.util import slugify
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers import entity_registry as er
from homeassistant.helpers import label_registry as lr
from homeassistant.helpers.aiohttp_client import async_get_clientsession
from homeassistant.helpers.event import async_track_time_interval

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
    for vista in (Elenco(hass, memoria), Pezzo(hass, memoria), Cancella(hass, memoria), Pesa(hass, memoria), Guarda(hass, diretta), Manda(hass, diretta), Suoni(hass, memoria), Suono(hass, memoria), SuoniFai(hass, memoria), Animali(hass, memoria), AnimaliFai(hass, memoria), Canzoni(hass, memoria), CanzoniTogli(hass, memoria)):
        hass.http.register_view(vista)
    hass.data[DOMAIN] = {}

    async def sentito(e):
        await reagisci(hass, e.data)

    @callback
    def imparo(e):
        hass.data[DOMAIN] = {**e.data, "quando": time.time()}

    async def assenti(_):
        await cerca_assenti(hass, memoria)

    async_track_time_interval(hass, assenti, timedelta(minutes=10))
    hass.bus.async_listen("bot_suono", sentito)
    hass.bus.async_listen("bot_imparo", imparo)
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


LISTE = ("visti", "sentiti", "gatti")          # la telecamera e i suoni, separati in plancia


class Elenco(_Memoria):
    url = "/api/bot_occhi/eventi/{prima}"
    name = "api:bot_occhi:eventi"

    async def get(self, request, prima):
        adulto(self.hass, request)
        cosa = request.query.get("cosa", "")
        return await self.chiedi("GET", f"eventi/{int(prima) if prima.isdecimal() else 0}" + (f"?cosa={cosa}" if cosa in LISTE else ""))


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
        if numero != "tutti" and numero not in LISTE and not numero.isdecimal():
            raise web.HTTPNotFound
        return await self.chiedi("POST", "eventi/cancella", json={"id": int(numero)} if numero.isdecimal() else {"tutti": True} | ({"cosa": numero} if numero in LISTE else {}))


class Pesa(_Memoria):
    url = "/api/bot_occhi/pesa/{numero}/{quanto}"
    name = "api:bot_occhi:pesa"

    async def post(self, request, numero, quanto):
        adulto(self.hass, request)
        if not numero.isdecimal() or quanto not in ("1", "2", "3"):
            raise web.HTTPNotFound
        return await self.chiedi("POST", "eventi/pesa", json={"id": int(numero), "importanza": int(quanto)})


# ---- suoni insegnati: elenco, esempi e reazioni

AZIONI = ("scene", "script", "light")


def telefoni(hass, persona):
    """I servizi di notifica dei telefoni di una persona: li sa l'app di Home Assistant, dall'utente con cui è entrata."""
    s = hass.states.get(persona)
    utente = s and persona.startswith("person.") and s.attributes.get("user_id")
    nomi = [slugify(f"mobile_app_{e.data.get('device_name', '')}") for e in hass.config_entries.async_entries("mobile_app") if utente and e.data.get("user_id") == utente]
    return [n for n in nomi if hass.services.has_service("notify", n)]


def ammessa(hass, entita):
    """Una luce, una scena, uno script. Mai le cose delicate: un suono si può imitare, anche dalla TV."""
    if entita.split(".")[0] not in AZIONI or entita.startswith("script.bot_") or hass.states.get(entita) is None:
        return False
    voce = er.async_get(hass).async_get(entita)
    delicate = {x.label_id for x in lr.async_get(hass).async_list_labels() if x.label_id in ("delicato", "delicato_da_acceso")}
    return not (voce and voce.labels & delicate)


def pulita(hass, r):
    """La reazione com'è arrivata dalla plancia, solo con quello che conosciamo."""
    if not isinstance(r, dict):
        raise web.HTTPBadRequest
    esito = {}
    if persone := [p for p in r.get("avvisa") or [] if isinstance(p, str) and telefoni(hass, p)]:
        esito["avvisa"] = persone
    if frase := " ".join(str(r.get("frase") or "").split())[:200]:
        esito["frase"] = frase
        if r.get("casse") is True:
            esito["casse"] = True
    if isinstance(r.get("azione"), str) and ammessa(hass, r["azione"]):
        esito["azione"] = r["azione"]
    for solo in ("solo_vuota", "solo_notte"):
        if r.get(solo) is True:
            esito[solo] = True
    return esito


def vale(hass, r, quando):
    """Le condizioni scelte in plancia. Se non si sa quanta gente c'è in casa, «solo se non c'è nessuno» non vale."""
    casa = hass.states.get("zone.home")
    ora = dt_util.as_local(dt_util.utc_from_timestamp(quando)).hour
    return not (r.get("solo_vuota") and (casa is None or casa.state != "0") or r.get("solo_notte") and 7 <= ora < 22)


async def reagisci(hass, d, prova=False):
    """Il bot ha riconosciuto un suono, ed è sicuro. Una parte che non riesce non ferma le altre."""
    try:
        r = pulita(hass, d.get("reazione"))
    except web.HTTPBadRequest:
        return
    quando = d.get("quando") or time.time()
    if not prova and not vale(hass, r, quando):
        return
    tardi = time.time() - quando > 120          # era scollegato: l'avviso serve ancora, accendere una luce no
    nome = str(d.get("nome") or "un suono")[:40]
    fai = [("notify", n, {"title": f"🔔 {nome}", "message": f"Il bot l'ha sentito alle {time.strftime('%H:%M', time.localtime(quando))}.",
                          "data": {"ttl": 0, "priority": "high", "clickAction": "/bot-casa/suoni", "url": "/bot-casa/suoni"}}) for p in r.get("avvisa", []) for n in telefoni(hass, p)]
    if not tardi:
        if "frase" in r:
            if r.get("casse") and hass.services.has_service("script", "annuncio"):
                fai.append(("script", "annuncio", {"messaggio": r["frase"]}))
            else:          # la dice il bot, anche se non vede nessuno
                hass.bus.async_fire("bot_avviso", {"id": "suono", "messaggio": r["frase"], "urgente": True, "conserva": False})
        if "azione" in r:
            fai.append(("homeassistant", "turn_on", {"entity_id": r["azione"]}))
    for dominio, servizio, dati in fai:
        try:
            await hass.services.async_call(dominio, servizio, dati, blocking=False)
        except Exception:          # un telefono tolto, uno script cancellato
            LOG.exception("reazione %s.%s non riuscita", dominio, servizio)


class Suoni(_Memoria):
    url = "/api/bot_occhi/suoni"
    name = "api:bot_occhi:suoni"

    async def get(self, request):
        adulto(self.hass, request)
        try:
            async with async_get_clientsession(self.hass).get(f"{self.memoria}/suoni", timeout=ClientTimeout(total=15)) as r:
                r.raise_for_status()
                d = await r.json()
        except (ClientError, asyncio.TimeoutError):
            raise web.HTTPBadGateway from None
        d["imparo"] = self.hass.data[DOMAIN]
        d["persone"] = [{"id": s.entity_id, "nome": s.name} for s in self.hass.states.async_all("person") if telefoni(self.hass, s.entity_id)]
        d["azioni"] = sorted(({"id": s.entity_id, "nome": s.name} for s in self.hass.states.async_all(AZIONI) if ammessa(self.hass, s.entity_id)), key=lambda x: (AZIONI.index(x["id"].split(".")[0]), x["nome"].lower()))
        return self.json(d, headers={"Cache-Control": "private, no-store"})


class Suono(_Memoria):
    url = "/api/bot_occhi/suono/{numero}"
    name = "api:bot_occhi:suono"

    async def get(self, request, numero):
        adulto(self.hass, request)
        if not numero.isdecimal():
            raise web.HTTPNotFound
        return await self.chiedi("GET", f"suoni/{numero}")


class SuoniFai(_Memoria):
    url = "/api/bot_occhi/suoni/{cosa}"
    name = "api:bot_occhi:suoni:fai"
    DOVE = {"nuovo": "suoni/nuovo", "cambia": "suoni/cambia", "togli": "suoni/togli", "esempio": "suoni/esempio/togli", "etichetta": "eventi/etichetta"}

    async def post(self, request, cosa):
        adulto(self.hass, request)
        try:
            d = await request.json()
        except ValueError:
            raise web.HTTPBadRequest from None
        if not isinstance(d, dict):
            raise web.HTTPBadRequest
        if cosa == "impara":          # 0 = smetti
            self.hass.data[DOMAIN] = {}
            self.hass.bus.async_fire("bot_impara", {"id": int(d.get("id") or 0)})
            return self.json({})
        if cosa == "prova":
            await reagisci(self.hass, {"nome": d.get("nome"), "reazione": d.get("reazione")}, prova=True)
            return self.json({})
        if cosa not in self.DOVE:
            raise web.HTTPNotFound
        if "reazione" in d:
            d["reazione"] = pulita(self.hass, d["reazione"])
        r = await self.chiedi("POST", self.DOVE[cosa], json=d)
        self.hass.bus.async_fire("bot_suoni")          # il telefono rilegge l'elenco
        return r


# ---- animali di casa: chi sono, quando sono passati, avviso se uno non si vede da troppo

async def cerca_assenti(hass, memoria):
    guardia = hass.states.get("input_boolean.bot_sorveglia")
    if guardia is None or guardia.state != "on":          # se non guarda nessuno, «non visto» non vuol dire niente
        return
    try:
        async with async_get_clientsession(hass).post(f"{memoria}/animali/assenti", json={}, timeout=ClientTimeout(total=15)) as r:
            r.raise_for_status()
            assenti = (await r.json())["assenti"]
    except (ClientError, asyncio.TimeoutError):
        return
    for a in assenti:
        for n in {n for p in a["avvisa"] for n in telefoni(hass, p)}:
            try:
                await hass.services.async_call("notify", n, {"title": f"🐾 {a['nome']}", "message": f"Sono {a['ore']} ore che non passa davanti al bot. Può essere solo in un'altra stanza: dai un'occhiata.",
                                                             "data": {"clickAction": "/bot-casa/gatti", "url": "/bot-casa/gatti"}}, blocking=False)
            except Exception:
                LOG.exception("avviso %s non riuscito", n)


class Animali(_Memoria):
    url = "/api/bot_occhi/animali"
    name = "api:bot_occhi:animali"

    async def get(self, request):
        adulto(self.hass, request)
        try:
            async with async_get_clientsession(self.hass).get(f"{self.memoria}/animali", timeout=ClientTimeout(total=15)) as r:
                r.raise_for_status()
                d = await r.json()
        except (ClientError, asyncio.TimeoutError):
            raise web.HTTPBadGateway from None
        d["persone"] = [{"id": s.entity_id, "nome": s.name} for s in self.hass.states.async_all("person") if telefoni(self.hass, s.entity_id)]
        return self.json(d, headers={"Cache-Control": "private, no-store"})


class AnimaliFai(_Memoria):
    url = "/api/bot_occhi/animali/{cosa}"
    name = "api:bot_occhi:animali:fai"

    async def post(self, request, cosa):
        adulto(self.hass, request)
        try:
            d = await request.json()
        except ValueError:
            raise web.HTTPBadRequest from None
        if not isinstance(d, dict) or cosa not in ("nuovo", "cambia", "togli", "etichetta"):
            raise web.HTTPBadRequest
        if "avvisa" in d:
            d["avvisa"] = [p for p in d["avvisa"] or [] if isinstance(p, str) and telefoni(self.hass, p)]
        r = await self.chiedi("POST", f"animali/{cosa}", json=d)
        self.hass.bus.async_fire("bot_suoni")          # il telefono rilegge anche i colori
        return r


# ---- canzoni sentite in casa: solo titoli e copertine, l'audio non c'è

class Canzoni(_Memoria):
    url = "/api/bot_occhi/musica/{cosa}/{numero}"
    name = "api:bot_occhi:musica"

    async def get(self, request, cosa, numero):
        adulto(self.hass, request)
        if cosa not in ("canzoni", "copertina") or not numero.isdecimal():
            raise web.HTTPNotFound
        return await self.chiedi("GET", f"{cosa}/{numero}")


class CanzoniTogli(_Memoria):
    url = "/api/bot_occhi/musica/togli/{numero}"
    name = "api:bot_occhi:musica:togli"

    async def post(self, request, numero):
        adulto(self.hass, request)
        if numero != "tutte" and not numero.isdecimal():
            raise web.HTTPNotFound
        return await self.chiedi("POST", "canzoni/togli", json={"tutte": True} if numero == "tutte" else {"id": int(numero)})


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
