const { getMarket } = require("../server");

module.exports = async (req, res) => {
  if (req.method !== "GET") {
    res.setHeader("Allow", "GET");
    res.status(405).json({ error: "Method not allowed." });
    return;
  }

  try {
    const data = await getMarket(req.query.refresh === "1");
    res.setHeader("Cache-Control", "no-store");
    res.status(200).json(data);
  } catch (error) {
    res.status(502).json({
      error: "Unable to reach PSX or read its public market page.",
      details: error.message
    });
  }
};
