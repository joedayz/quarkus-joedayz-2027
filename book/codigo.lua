-- En el PDF, permite partir de línea el código en línea largo (propiedades, rutas, URL).
local especiales = {
  ["\\"] = "\\textbackslash{}", ["{"] = "\\{", ["}"] = "\\}", ["$"] = "\\$", ["&"] = "\\&",
  ["#"] = "\\#", ["%"] = "\\%", ["_"] = "\\_", ["^"] = "\\textasciicircum{}", ["~"] = "\\textasciitilde{}",
}

function Code(el)
  if not FORMAT:match("latex") or #el.text < 14 then return nil end
  local salida = el.text:gsub(".", function(c)
    local texto = especiales[c] or c
    if c:match("[%./=_%?:,(-]") then texto = texto .. "\\allowbreak{}" end
    return texto
  end)
  return pandoc.RawInline("latex", "\\texttt{" .. salida .. "}")
end
