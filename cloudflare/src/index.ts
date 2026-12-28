export default {
  fetch(request: Request): Response {
    const { pathname } = new URL(request.url);
    return pathname === "/api/health"
      ? Response.json({ status: "ok" })
      : Response.json({ error: "Not found" }, { status: 404 });
  },
};
