from clasificador import clasificar

casos = [
    "Hay una lámpara apagada frente al parque y está muy oscuro",
    "Se cayó un árbol sobre la banqueta",
    "Llevan 3 días sin pasar el camión de la basura en mi calle",
    "Hay un perro muerto en la esquina",
    "Hay un bache enorme en la avenida",
    "Se rompió un tubo y sale agua en la calle",
]
for t in casos:
    print(t, "→", clasificar(t), "\n")