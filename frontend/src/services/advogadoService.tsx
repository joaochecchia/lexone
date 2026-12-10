import { api } from "@/lib/api";
import { Advogado } from "@/types/advogado";
import { ApiResponse } from "@/types/apiResponse";

const normalizeAdvogado = (body: any): Advogado => ({
  id: body?.advogadoId ?? body?.id,
  usuarioId: body?.usuarioId,
  escritorioId: body?.escritorioId,
  nome: body?.nome,
  email: body?.email,
  oab: body?.oab,
  telefone: body?.telefone,
  ativo: body?.ativo,
});

export const getAdvogado = async (): Promise<Advogado | null> => {
  const response = await api.get<ApiResponse<any>>("/advogado/me");
  return normalizeAdvogado(response.data.Body);
};

export const getAdvogadosByEscritorioId = async (escritorioId: number): Promise<Advogado[]> => {
  const response = await api.get<ApiResponse<any[]>>(
    `/advogado/getByEscritorioId/${escritorioId}`
  );
  return (response.data.Body ?? []).map(normalizeAdvogado);
};

export const createAdvogado = async (data: {
  nome: string;
  email: string;
  senha: string;
  oab: string;
  telefone: string;
  escritorioId: number;
}): Promise<Advogado> => {
  const response = await api.post<ApiResponse<any>>("/advogado", data);
  return normalizeAdvogado(response.data.Body);
};

export const updateAdvogado = async (
  id: number,
  data: Partial<{ nome: string; email: string; oab: string; telefone: string }>
): Promise<Advogado> => {
  const response = await api.put<ApiResponse<any>>(`/advogado/${id}`, data);
  return normalizeAdvogado(response.data.Body);
};

export const updateMeuAdvogado = async (
  data: Partial<{ nome: string; email: string; oab: string; telefone: string }>
): Promise<Advogado> => {
  const response = await api.put<ApiResponse<any>>("/advogado/me", data);
  return normalizeAdvogado(response.data.Body);
};

export const deleteAdvogado = async (id: number): Promise<void> => {
  await api.delete(`/advogado/${id}`);
};
