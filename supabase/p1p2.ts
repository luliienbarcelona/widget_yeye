// Esposas: la función que lee y escribe por los widgets, la paginita y la app.
// Nombre de la función en Supabase: p1p2  (con "Verify JWT" apagado)
// Secrets que necesita: CLAVE_LULI y CLAVE_YEYE

import { createClient } from "npm:@supabase/supabase-js@2";

const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
const ZONA = "Europe/Madrid";
const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "content-type, x-clave",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
};
const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { ...CORS, "content-type": "application/json" } });
const otra = (a: string) => (a === "luli" ? "yeye" : "luli");
const diaDe = (d: Date) => new Intl.DateTimeFormat("en-CA", { timeZone: ZONA }).format(d); // AAAA-MM-DD
const esAutora = (a: unknown) => a === "luli" || a === "yeye";
const esFecha = (f: unknown) => typeof f === "string" && /^\d{4}-\d{2}-\d{2}$/.test(f);
const restar = (dia: string, n: number) => new Date(Date.parse(dia + "T12:00:00Z") - n * 86400000).toISOString().slice(0, 10);

// Los estados que se pueden poner con un toque
const ESTADOS = ["trabajando", "durmiendo", "extrano", "comiendo", "calle", "tranqui"];

// Una pregunta por día, siempre la misma para las dos
const PREGUNTAS = [
  "¿Qué fue lo más lindo de tu día?",
  "¿Qué canción te hace pensar en mí?",
  "¿Qué cenaste hoy?",
  "¿Qué es lo primero que vamos a hacer cuando nos veamos?",
  "¿Qué te hizo reír hoy?",
  "¿Un lugar al que quieras ir conmigo?",
  "¿Qué extrañás de cuando estamos juntas?",
  "¿Qué estás escuchando últimamente?",
  "¿Un recuerdo nuestro que te guste mucho?",
  "¿Qué te gustaría que hagamos el próximo finde juntas?",
  "¿Cómo te sentís hoy, en una palabra?",
  "¿Qué comida te recuerda a mí?",
  "¿Qué es algo que nunca te dije y te gustaría escuchar?",
  "¿Qué serie o peli veríamos juntas esta noche?",
  "¿Qué hicieron hoy los perritos?",
  "¿Cuál es tu plan ideal de domingo conmigo?",
  "¿Qué te preocupa hoy, aunque sea un poquito?",
  "¿Qué te dio energía hoy?",
  "¿Qué te gustaría aprender juntas?",
  "¿Qué es lo que más te gusta de nuestra casa (o la que vamos a tener)?",
  "¿Un viaje que hagamos sí o sí?",
  "¿Qué te pondrías para nuestra próxima cita?",
  "¿Qué cosa chiquita te hace feliz?",
  "¿Qué le dirías a la vos de hace un año?",
  "¿Cuál fue tu momento favorito de la semana?",
  "¿Qué te gustaría que te cocine?",
  "¿Qué palabra nos define?",
  "¿Qué estás esperando con ganas?",
  "¿Qué tradición inventamos?",
  "¿A qué hora te fuiste a dormir ayer?",
  "¿Qué foto nuestra pondrías en la heladera?",
  "¿Qué te sorprendió hoy?",
  "¿Una canción para nuestro casamiento?",
  "¿Qué hiciste hoy que te dio orgullo?",
  "¿Qué te gustaría que te diga ahora mismo?",
  "¿Qué es lo primero que pensás cuando te despertás?",
  "¿Qué olor te recuerda a mí?",
  "¿Un antojo de hoy?",
  "¿Qué le contarías a alguien sobre cómo nos conocimos?",
  "¿Qué querés que hagamos para nuestro aniversario?",
];
const preguntaDe = (dia: string) => PREGUNTAS[Math.floor(Date.parse(dia + "T12:00:00Z") / 86400000) % PREGUNTAS.length];

function quien(req: Request): string | null {
  const clave = req.headers.get("x-clave") ?? "";
  if (clave && clave === Deno.env.get("CLAVE_LULI")) return "luli";
  if (clave && clave === Deno.env.get("CLAVE_YEYE")) return "yeye";
  return null;
}

async function firmar(path: string | null, segundos = 60 * 60 * 24): Promise<string | null> {
  if (!path) return null;
  const { data } = await db.storage.from("fotos").createSignedUrl(path, segundos);
  return data?.signedUrl ?? null;
}

// Días seguidos en que las dos hicieron algo (hoy cuenta si ya lo hicieron, si no se empieza por ayer)
function racha(dias: Record<string, string[]>, hoy: string): number {
  const ambas = (d: string) => (dias[d] ?? []).length === 2;
  let d = ambas(hoy) ? hoy : restar(hoy, 1);
  let n = 0;
  while (ambas(d) && n < 400) { n++; d = restar(d, 1); }
  return n;
}

async function leer(para: string) {
  const de = otra(para);
  const hoy = diaDe(new Date());
  const desde = restar(hoy, 120);
  const [nota, ajustes, notas, corazones, recuerdos, estado, resps] = await Promise.all([
    db.from("notas").select("texto, foto, creada").eq("autora", de).order("creada", { ascending: false }).limit(1).maybeSingle(),
    db.from("ajustes").select("clave, valor"),
    db.from("notas").select("autora, creada").gte("creada", desde + "T00:00:00Z"),
    db.from("corazones").select("dia, autora").gte("dia", desde),
    db.from("recuerdos").select("texto").order("creado", { ascending: false }).limit(50),
    db.from("estados").select("estado, cambiado").eq("autora", de).maybeSingle(),
    db.from("respuestas").select("dia, autora, texto").gte("dia", desde),
  ]);
  for (const r of [nota, ajustes, notas, corazones, recuerdos, estado, resps]) if (r.error) throw r.error;

  const aj: Record<string, string | null> = {};
  for (const a of ajustes.data ?? []) aj[a.clave] = a.valor;

  const todos: Record<string, string[]> = {};
  const sumar = (dia: string, autora: string) => {
    todos[dia] ??= [];
    if (!todos[dia].includes(autora)) todos[dia].push(autora);
  };
  for (const n of notas.data ?? []) sumar(diaDe(new Date(n.creada)), n.autora);
  for (const c of corazones.data ?? []) sumar(c.dia, c.autora);
  for (const r of resps.data ?? []) sumar(r.dia, r.autora);

  // Para los widgets alcanza con las últimas 4 semanas
  const dias: Record<string, string[]> = {};
  for (const [d, v] of Object.entries(todos)) if (d >= restar(hoy, 28)) dias[d] = v;

  const hoyResps = (resps.data ?? []).filter((r) => r.dia === hoy);
  const mia = hoyResps.find((r) => r.autora === para);
  const suya = hoyResps.find((r) => r.autora === de);

  return {
    de,
    hoy,
    nota: nota.data ? { texto: nota.data.texto, foto: await firmar(nota.data.foto), creada: nota.data.creada } : null,
    encuentro: aj.proximo_encuentro ?? null,
    aniversario: aj.aniversario ?? "01-29",
    zona: aj["zona_" + de] ?? null,
    estado: estado.data ? { estado: estado.data.estado, cambiado: estado.data.cambiado } : null,
    // La respuesta de la otra se ve recién cuando contestás vos
    pregunta: { texto: preguntaDe(hoy), mia: mia?.texto ?? null, suya: mia ? (suya?.texto ?? null) : null, contesto: !!suya },
    racha: racha(todos, hoy),
    dias,
    recuerdos: (recuerdos.data ?? []).map((r) => r.texto),
  };
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: CORS });
  const url = new URL(req.url);
  try {
    if (req.method === "GET") {
      // El álbum muestra todo el historial, así que pide la clave
      if (url.searchParams.get("album") === "1") {
        const autora = quien(req);
        if (!autora) return json({ error: "clave incorrecta" }, 401);
        const antes = url.searchParams.get("antes");
        let q = db.from("notas").select("autora, texto, foto, creada").order("creada", { ascending: false }).limit(30);
        if (antes) q = q.lt("creada", antes);
        const { data, error } = await q;
        if (error) throw error;
        const items = await Promise.all((data ?? []).map(async (n) => ({ ...n, foto: await firmar(n.foto, 60 * 60) })));
        return json({ items });
      }
      const para = url.searchParams.get("para");
      if (!esAutora(para)) return json({ error: "falta para=luli o para=yeye" }, 400);
      return json(await leer(para!));
    }

    if (req.method === "POST") {
      const body = await req.json();

      // Desde los widgets, sin clave: el corazón y el estado (lo peor que puede pasar es un cambio de más)
      if (body.tipo === "corazon") {
        if (!esAutora(body.autora) || !esFecha(body.dia)) return json({ error: "datos inválidos" }, 400);
        const { error } = body.quitar === true
          ? await db.from("corazones").delete().eq("dia", body.dia).eq("autora", body.autora)
          : await db.from("corazones").upsert({ dia: body.dia, autora: body.autora });
        if (error) throw error;
        return json({ ok: true });
      }
      if (body.tipo === "estado") {
        if (!esAutora(body.autora) || !ESTADOS.includes(body.estado)) return json({ error: "estado inválido" }, 400);
        const { error } = await db.from("estados").upsert({ autora: body.autora, estado: body.estado, cambiado: new Date().toISOString() });
        if (error) throw error;
        return json({ ok: true });
      }

      const autora = quien(req);
      if (!autora) return json({ error: "clave incorrecta" }, 401);

      if (body.tipo === "nota") {
        const texto = typeof body.texto === "string" ? body.texto.trim().slice(0, 140) : null;
        let foto: string | null = null;
        if (typeof body.foto === "string" && body.foto.length > 0) {
          const bytes = Uint8Array.from(atob(body.foto), (c) => c.charCodeAt(0));
          if (bytes.length > 1_500_000) return json({ error: "foto muy pesada" }, 400);
          foto = `${autora}/${Date.now()}.jpg`;
          const { error } = await db.storage.from("fotos").upload(foto, bytes, { contentType: "image/jpeg" });
          if (error) throw error;
        }
        if (!texto && !foto) return json({ error: "nota vacía" }, 400);
        const { error } = await db.from("notas").insert({ autora, texto, foto });
        if (error) throw error;
        return json({ ok: true });
      }

      if (body.tipo === "respuesta") {
        const texto = typeof body.texto === "string" ? body.texto.trim().slice(0, 80) : "";
        if (!texto) return json({ error: "respuesta vacía" }, 400);
        const { error } = await db.from("respuestas").upsert({ dia: diaDe(new Date()), autora, texto });
        if (error) throw error;
        return json({ ok: true });
      }

      if (body.tipo === "zona") {
        if (typeof body.zona !== "string" || !/^[A-Za-z_]+(\/[A-Za-z0-9_+\-]+)*$/.test(body.zona)) return json({ error: "zona inválida" }, 400);
        const { error } = await db.from("ajustes").upsert({ clave: "zona_" + autora, valor: body.zona });
        if (error) throw error;
        return json({ ok: true });
      }

      if (body.tipo === "encuentro") {
        if (body.fecha !== null && !esFecha(body.fecha)) return json({ error: "fecha inválida" }, 400);
        const { error } = await db.from("ajustes").update({ valor: body.fecha }).eq("clave", "proximo_encuentro");
        if (error) throw error;
        return json({ ok: true });
      }

      if (body.tipo === "recuerdo") {
        const texto = typeof body.texto === "string" ? body.texto.trim().slice(0, 80) : "";
        if (!texto) return json({ error: "recuerdo vacío" }, 400);
        const { error } = await db.from("recuerdos").insert({ texto });
        if (error) throw error;
        return json({ ok: true });
      }

      return json({ error: "tipo desconocido" }, 400);
    }

    return json({ error: "método no permitido" }, 405);
  } catch (e) {
    return json({ error: String((e as Error)?.message ?? e) }, 500);
  }
});
