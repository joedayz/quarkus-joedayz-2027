-- Las rutas relativas del repositorio no existen dentro del PDF o EPUB: se enlazan a GitHub.
local base = "https://github.com/joedayz/quarkus-joedayz-2027/blob/main/"
function Link(el)
  if el.target:sub(1, 3) == "../" then
    el.target = base .. el.target:sub(4)
    return el
  end
end
